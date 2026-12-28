package com.raihan.aiagent.data.workspace

import android.content.Context
import com.raihan.aiagent.domain.model.ProjectType
import com.raihan.aiagent.domain.model.WorkspaceFile
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Sandboxed filesystem manager for project workspaces inside app-private storage.
 * Enforces strict canonical-path boundary checks so AI tool calls can never escape
 * the active project folder.
 */
class ProjectWorkspaceManager(private val context: Context) {

    private val workspacesRoot: File = File(context.filesDir, "workspaces").apply { mkdirs() }
    private val exportsRoot: File = File(context.filesDir, "exports").apply { mkdirs() }

    fun createProjectWorkspace(projectId: String, projectName: String, type: ProjectType): File {
        val dir = File(workspacesRoot, sanitizeId(projectId)).apply { mkdirs() }
        val files = ProjectTemplates.generate(projectName, type)
        files.forEach { (relPath, content) ->
            writeFile(dir.absolutePath, relPath, content)
        }
        return dir
    }

    fun deleteProjectWorkspace(projectId: String): Boolean {
        val dir = File(workspacesRoot, sanitizeId(projectId))
        return if (dir.exists()) dir.deleteRecursively() else true
    }

    fun resolveSafe(rootPath: String, relativePath: String): File {
        val root = File(rootPath).canonicalFile
        val clean = relativePath.trim().removePrefix("/").ifBlank { "." }
        val target = File(root, clean).canonicalFile
        if (target.path != root.path && !target.path.startsWith(root.path + File.separator)) {
            throw SecurityException("Access denied: path escapes project workspace ($relativePath)")
        }
        return target
    }

    fun listFiles(rootPath: String): List<WorkspaceFile> {
        val root = File(rootPath).canonicalFile
        if (!root.exists()) return emptyList()
        return root.walkTopDown()
            .filter { it.path != root.path }
            .filter { !it.name.startsWith(".git") && it.name != "build" }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.relativeTo(root).path.lowercase() }))
            .map { file ->
                WorkspaceFile(
                    relativePath = file.relativeTo(root).path.replace('\\', '/'),
                    name = file.name,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isFile) file.length() else 0L,
                    lastModified = file.lastModified()
                )
            }
            .toList()
    }

    fun readFile(rootPath: String, relativePath: String): String {
        val target = resolveSafe(rootPath, relativePath)
        require(target.exists() && target.isFile) { "File not found: $relativePath" }
        require(target.length() <= 2 * 1024 * 1024) { "File too large (>2 MB) to open in editor: $relativePath" }
        return target.readText(Charsets.UTF_8)
    }

    fun writeFile(rootPath: String, relativePath: String, content: String): File {
        val target = resolveSafe(rootPath, relativePath)
        target.parentFile?.mkdirs()
        target.writeText(content, Charsets.UTF_8)
        return target
    }

    fun editFile(rootPath: String, relativePath: String, targetText: String, replacement: String): Boolean {
        val file = resolveSafe(rootPath, relativePath)
        require(file.exists() && file.isFile) { "File not found: $relativePath" }
        val original = file.readText(Charsets.UTF_8)
        if (!original.contains(targetText)) return false
        file.writeText(original.replace(targetText, replacement), Charsets.UTF_8)
        return true
    }

    fun deletePath(rootPath: String, relativePath: String): Boolean {
        val target = resolveSafe(rootPath, relativePath)
        val root = File(rootPath).canonicalFile
        require(target.path != root.path) { "Cannot delete the workspace root directory." }
        return if (target.exists()) target.deleteRecursively() else false
    }

    fun createDirectory(rootPath: String, relativePath: String): File {
        val target = resolveSafe(rootPath, relativePath)
        target.mkdirs()
        return target
    }

    fun searchInWorkspace(rootPath: String, query: String, maxResults: Int = 50): List<Pair<String, String>> {
        if (query.isBlank()) return emptyList()
        val root = File(rootPath).canonicalFile
        val results = mutableListOf<Pair<String, String>>()
        root.walkTopDown()
            .filter { it.isFile && it.length() < 512 * 1024 }
            .forEach { file ->
                if (results.size >= maxResults) return@forEach
                val rel = file.relativeTo(root).path.replace('\\', '/')
                runCatching {
                    file.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                        if (results.size < maxResults && line.contains(query, ignoreCase = true)) {
                            results.add(rel to "L${idx + 1}: ${line.trim().take(160)}")
                        }
                    }
                }
            }
        return results
    }

    fun inspectProjectSummary(rootPath: String): String {
        val files = listFiles(rootPath)
        val totalFiles = files.count { !it.isDirectory }
        val totalBytes = files.sumOf { it.sizeBytes }
        val hasGradle = files.any { it.name.endsWith("build.gradle.kts") || it.name.endsWith("build.gradle") }
        val hasManifest = files.any { it.name == "AndroidManifest.xml" }
        val hasPackageJson = files.any { it.name == "package.json" }
        val hasIndexHtml = files.any { it.name == "index.html" }
        val fileList = files.take(80).joinToString("\n") {
            if (it.isDirectory) "  [DIR]  ${it.relativePath}/"
            else "  [FILE] ${it.relativePath} (${it.sizeBytes} B)"
        }
        return buildString {
            appendLine("Total files: $totalFiles (${totalBytes / 1024} KB)")
            appendLine("Detected: Gradle=$hasGradle, AndroidManifest=$hasManifest, package.json=$hasPackageJson, index.html=$hasIndexHtml")
            appendLine("Tree:")
            append(fileList)
            if (files.size > 80) append("\n  ... (${files.size - 80} more entries)")
        }
    }

    fun exportProjectZip(rootPath: String, projectName: String): File {
        val root = File(rootPath).canonicalFile
        require(root.exists()) { "Workspace folder does not exist." }
        val safeName = projectName.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "project" }
        val outZip = File(exportsRoot, "${safeName}-${System.currentTimeMillis()}.zip")
        ZipOutputStream(FileOutputStream(outZip)).use { zos ->
            root.walkTopDown()
                .filter { it.isFile }
                .forEach { file ->
                    val entryName = file.relativeTo(root).path.replace('\\', '/')
                    zos.putNextEntry(ZipEntry(entryName))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
        }
        return outZip
    }

    fun findPreviewHtmlFile(rootPath: String): File? {
        val root = File(rootPath).canonicalFile
        val direct = File(root, "index.html")
        if (direct.exists() && direct.isFile) return direct
        val publicIndex = File(root, "public/index.html")
        if (publicIndex.exists() && publicIndex.isFile) return publicIndex
        return root.walkTopDown().firstOrNull { it.isFile && it.extension.equals("html", true) }
    }

    fun getExportsDir(): File = exportsRoot

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "default" }
}
