package com.raihan.aiagent.domain.agent

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.raihan.aiagent.data.remote.BackendClient
import com.raihan.aiagent.data.workspace.ProjectWorkspaceManager

/**
 * Gemini function declarations & sandboxed executor for RAIHAN AI AGENT.
 * Controls real file operations in the active project workspace and optional
 * backend-isolated terminal / build actions. Never fakes results.
 */
object AgentTools {

    val DESTRUCTIVE_TOOLS = setOf("delete_file", "run_terminal")

    fun buildFunctionDeclarations(): JsonArray = JsonArray().apply {
        add(tool("list_files", "List all files and folders in the active project workspace."))
        add(tool("inspect_project", "Inspect project structure, file count, and detected frameworks (Gradle, AndroidManifest, package.json, index.html)."))
        add(tool(
            "read_file",
            "Read a text file from the active project workspace.",
            mapOf("path" to ("string" to "Relative path inside the project workspace")),
            listOf("path")
        ))
        add(tool(
            "write_file",
            "Create or completely overwrite a file in the active project workspace.",
            mapOf(
                "path" to ("string" to "Relative file path inside the project"),
                "content" to ("string" to "Complete file content to write")
            ),
            listOf("path", "content")
        ))
        add(tool(
            "edit_file",
            "Replace an exact target snippet inside an existing file with replacement text.",
            mapOf(
                "path" to ("string" to "Relative file path"),
                "target" to ("string" to "Exact existing text to replace"),
                "replacement" to ("string" to "New replacement text")
            ),
            listOf("path", "target", "replacement")
        ))
        add(tool(
            "create_directory",
            "Create a directory inside the active project workspace.",
            mapOf("path" to ("string" to "Relative directory path")),
            listOf("path")
        ))
        add(tool(
            "delete_file",
            "Delete a file or directory from the active project workspace (requires user approval).",
            mapOf("path" to ("string" to "Relative path to delete")),
            listOf("path")
        ))
        add(tool(
            "search_code",
            "Search for text across files in the active project workspace.",
            mapOf("query" to ("string" to "Search query text")),
            listOf("query")
        ))
        add(tool(
            "run_terminal",
            "Execute a permitted command inside the isolated cloud Linux container (requires backend server URL and user approval).",
            mapOf("command" to ("string" to "Shell command to run (e.g. gradle, git, node, python3)")),
            listOf("command")
        ))
    }

    private fun tool(
        name: String,
        description: String,
        properties: Map<String, Pair<String, String>> = emptyMap(),
        required: List<String> = emptyList()
    ): JsonObject = JsonObject().apply {
        addProperty("name", name)
        addProperty("description", description)
        if (properties.isNotEmpty()) {
            add("parameters", JsonObject().apply {
                addProperty("type", "OBJECT")
                add("properties", JsonObject().apply {
                    properties.forEach { (key, spec) ->
                        add(key, JsonObject().apply {
                            addProperty("type", spec.first.uppercase())
                            addProperty("description", spec.second)
                        })
                    }
                })
                if (required.isNotEmpty()) {
                    add("required", JsonArray().apply { required.forEach { add(it) } })
                }
            })
        }
    }

    data class ExecutionOutcome(
        val success: Boolean,
        val summary: String,
        val output: String
    )

    suspend fun execute(
        toolName: String,
        args: JsonObject,
        projectId: String,
        projectRootPath: String,
        workspaceManager: ProjectWorkspaceManager,
        backendClient: BackendClient
    ): ExecutionOutcome = try {
        when (toolName) {
            "list_files" -> {
                val files = workspaceManager.listFiles(projectRootPath)
                val out = if (files.isEmpty()) "(empty workspace)"
                else files.joinToString("\n") {
                    if (it.isDirectory) "[DIR] ${it.relativePath}/" else "[FILE] ${it.relativePath} (${it.sizeBytes} B)"
                }
                ExecutionOutcome(true, "Listed ${files.size} workspace entries", out)
            }
            "inspect_project" -> {
                val summary = workspaceManager.inspectProjectSummary(projectRootPath)
                ExecutionOutcome(true, "Inspected project workspace", summary)
            }
            "read_file" -> {
                val path = args.get("path")?.asString ?: throw IllegalArgumentException("Missing 'path'")
                val content = workspaceManager.readFile(projectRootPath, path)
                ExecutionOutcome(true, "Read $path (${content.length} chars)", content.take(12000))
            }
            "write_file" -> {
                val path = args.get("path")?.asString ?: throw IllegalArgumentException("Missing 'path'")
                val content = args.get("content")?.asString ?: ""
                workspaceManager.writeFile(projectRootPath, path, content)
                ExecutionOutcome(true, "Wrote $path (${content.length} chars)", "File saved successfully: $path")
            }
            "edit_file" -> {
                val path = args.get("path")?.asString ?: throw IllegalArgumentException("Missing 'path'")
                val target = args.get("target")?.asString ?: throw IllegalArgumentException("Missing 'target'")
                val replacement = args.get("replacement")?.asString ?: ""
                val ok = workspaceManager.editFile(projectRootPath, path, target, replacement)
                if (ok) ExecutionOutcome(true, "Edited $path", "Updated $path successfully.")
                else ExecutionOutcome(false, "Edit failed: target snippet not found in $path", "Target snippet did not match file content.")
            }
            "create_directory" -> {
                val path = args.get("path")?.asString ?: throw IllegalArgumentException("Missing 'path'")
                workspaceManager.createDirectory(projectRootPath, path)
                ExecutionOutcome(true, "Created directory $path", "Directory created: $path")
            }
            "delete_file" -> {
                val path = args.get("path")?.asString ?: throw IllegalArgumentException("Missing 'path'")
                val deleted = workspaceManager.deletePath(projectRootPath, path)
                ExecutionOutcome(
                    deleted,
                    if (deleted) "Deleted $path" else "Path not found: $path",
                    if (deleted) "Deleted $path from workspace." else "Nothing deleted; path does not exist."
                )
            }
            "search_code" -> {
                val query = args.get("query")?.asString ?: throw IllegalArgumentException("Missing 'query'")
                val hits = workspaceManager.searchInWorkspace(projectRootPath, query)
                val out = if (hits.isEmpty()) "No matches for '$query'."
                else hits.joinToString("\n") { "${it.first} -> ${it.second}" }
                ExecutionOutcome(true, "Searched '$query' (${hits.size} hits)", out)
            }
            "run_terminal" -> {
                val command = args.get("command")?.asString ?: throw IllegalArgumentException("Missing 'command'")
                if (!backendClient.isConfigured) {
                    ExecutionOutcome(
                        false,
                        "Terminal unavailable (no backend configured)",
                        "Cannot execute '$command': Cloud Linux backend URL is not configured in Settings. Never pretend a command ran."
                    )
                } else {
                    val res = backendClient.executeTerminalCommand(projectId, command)
                    ExecutionOutcome(
                        res.ok,
                        "Ran '$command' (exit=${res.exitCode ?: "?"})",
                        res.output.take(10000)
                    )
                }
            }
            else -> ExecutionOutcome(false, "Unknown tool: $toolName", "Unsupported tool name.")
        }
    } catch (e: Exception) {
        ExecutionOutcome(false, "$toolName failed", e.message ?: "Unexpected error")
    }
}
