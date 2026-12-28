package com.raihan.aiagent.domain.agent

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.raihan.aiagent.core.PreferencesStore
import com.raihan.aiagent.data.remote.BackendClient
import com.raihan.aiagent.data.remote.GeminiClient
import com.raihan.aiagent.data.workspace.ProjectWorkspaceManager
import com.raihan.aiagent.domain.model.AppLanguage
import com.raihan.aiagent.domain.model.MemoryItem
import com.raihan.aiagent.domain.model.PendingApproval
import com.raihan.aiagent.domain.model.Project
import com.raihan.aiagent.domain.model.ToolExecutionRecord
import java.util.UUID

/**
 * Real autonomous tool-calling loop for RAIHAN AI AGENT:
 * Understand -> Plan -> Read/Write/Edit/Search/Delete/Run -> Inspect Errors -> Verify -> Report honestly.
 */
class AgentEngine(
    private val geminiClient: GeminiClient,
    private val workspaceManager: ProjectWorkspaceManager,
    private val backendClient: BackendClient,
    private val prefs: PreferencesStore
) {
    private val gson = Gson()
    private val maxSteps = 10

    data class AgentRunResult(
        val finalText: String,
        val toolRecords: List<ToolExecutionRecord>
    )

    suspend fun runAutonomousTurn(
        model: String,
        conversationHistory: JsonArray,
        activeProject: Project?,
        memoryItems: List<MemoryItem>,
        onStatus: (String) -> Unit,
        onToolExecuted: (ToolExecutionRecord) -> Unit,
        requestApproval: suspend (PendingApproval) -> Boolean
    ): AgentRunResult {
        val systemPrompt = buildSystemPrompt(activeProject, memoryItems, agentMode = activeProject != null)
        val contents = JsonArray().apply {
            conversationHistory.forEach { add(it.deepCopy()) }
        }
        val declarations = if (activeProject != null) {
            AgentTools.buildFunctionDeclarations()
        } else {
            JsonArray()
        }

        val toolRecords = mutableListOf<ToolExecutionRecord>()
        val narrativeParts = mutableListOf<String>()

        for (step in 1..maxSteps) {
            onStatus(if (step == 1) "Thinking & planning..." else "Agent step $step/$maxSteps...")
            val turn = geminiClient.generateWithTools(
                model = model,
                systemInstruction = systemPrompt,
                contents = contents,
                functionDeclarations = declarations
            )

            if (turn.text.isNotBlank()) {
                narrativeParts.add(turn.text.trim())
            }

            if (turn.functionCalls.isEmpty() || activeProject == null) {
                break
            }

            // Append the model's functionCall message to conversation state.
            contents.add(JsonObject().apply {
                addProperty("role", "model")
                add("parts", turn.rawModelParts)
            })

            val responseParts = JsonArray()
            for (fc in turn.functionCalls) {
                val requiresApproval = prefs.requireApprovalForDestructiveOps &&
                    fc.name in AgentTools.DESTRUCTIVE_TOOLS

                val approved = if (requiresApproval) {
                    val approval = PendingApproval(
                        id = UUID.randomUUID().toString(),
                        toolName = fc.name,
                        title = "Approve ${fc.name}?",
                        description = if (fc.name == "delete_file") {
                            "The agent wants to delete a file or folder in ${activeProject.name}."
                        } else {
                            "The agent wants to run a terminal command in the isolated Linux backend."
                        },
                        details = gson.toJson(fc.args)
                    )
                    requestApproval(approval)
                } else {
                    true
                }

                val outcome = if (!approved) {
                    AgentTools.ExecutionOutcome(
                        success = false,
                        summary = "${fc.name} denied by user",
                        output = "User denied permission for this operation. Adjust your plan without running it."
                    )
                } else {
                    onStatus("Running tool: ${fc.name}...")
                    AgentTools.execute(
                        toolName = fc.name,
                        args = fc.args,
                        projectId = activeProject.id,
                        projectRootPath = activeProject.rootPath,
                        workspaceManager = workspaceManager,
                        backendClient = backendClient
                    )
                }

                val record = ToolExecutionRecord(
                    toolName = fc.name,
                    summary = outcome.summary,
                    argsJson = gson.toJson(fc.args),
                    output = outcome.output.take(4000),
                    succeeded = outcome.success
                )
                toolRecords.add(record)
                onToolExecuted(record)

                responseParts.add(JsonObject().apply {
                    add("functionResponse", JsonObject().apply {
                        addProperty("name", fc.name)
                        add("response", JsonObject().apply {
                            addProperty("ok", outcome.success)
                            addProperty("summary", outcome.summary)
                            addProperty("output", outcome.output)
                        })
                    })
                })
            }

            // Append tool execution results back to Gemini for the next reasoning step.
            contents.add(JsonObject().apply {
                addProperty("role", "user")
                add("parts", responseParts)
            })
        }

        val finalText = narrativeParts.joinToString("\n\n").ifBlank {
            if (toolRecords.isNotEmpty()) {
                "Completed ${toolRecords.size} tool operation(s). Check the execution trace above."
            } else {
                "No response text returned by Gemini."
            }
        }
        return AgentRunResult(finalText, toolRecords)
    }

    fun buildSystemPrompt(
        activeProject: Project?,
        memoryItems: List<MemoryItem>,
        agentMode: Boolean
    ): String = buildString {
        appendLine("You are RAIHAN AI AGENT (Ultimate Edition), a world-class autonomous software architect and coding agent.")
        val langHint = when (prefs.language) {
            AppLanguage.BENGALI -> "Respond in natural Bengali (বাংলা) unless the user writes in another language. Keep code and identifiers in English."
            AppLanguage.HINDI -> "Respond in natural Hindi (हिन्दी) unless the user writes in another language. Keep code and identifiers in English."
            AppLanguage.ENGLISH -> "Respond clearly in the same language the user writes (supports English, Bengali, and Hindi)."
        }
        appendLine(langHint)
        appendLine()
        appendLine("Strict truthfulness rules:")
        appendLine("- Never pretend a file was edited, a command was executed, or an APK/game was built unless a real tool returned ok=true.")
        appendLine("- If a backend/cloud builder is unavailable, clearly say so and explain what the user needs to configure.")
        appendLine("- Write complete, working, production-ready code — never placeholder stubs.")
        appendLine()

        if (activeProject != null) {
            appendLine("Active project workspace:")
            appendLine("- Name: ${activeProject.name}")
            appendLine("- Type: ${activeProject.type.displayName}")
            appendLine("- Description: ${activeProject.description}")
            if (agentMode) {
                appendLine("- Autonomous tools are enabled. Inspect files first when editing existing code, make real file writes/edits, verify your changes, and summarize the completed files honestly.")
            }
            appendLine()
        } else {
            appendLine("No project workspace is currently active. Suggest creating/selecting a project when the user wants you to create or edit real project files.")
            appendLine()
        }

        if (prefs.memoryEnabled && memoryItems.isNotEmpty()) {
            appendLine("User/project memory:")
            memoryItems.take(15).forEach {
                appendLine("- ${it.key}: ${it.value}")
            }
        }
    }
}
