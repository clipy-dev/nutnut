package dev.clipy.nutnut.agent

import org.json.JSONArray
import org.json.JSONObject

fun toolDefinitions(): JSONArray {
    return JSONArray()
        .put(functionTool(
            name = "list_dir",
            description = "List files and directories inside the workspace.",
            properties = JSONObject().put("path", stringProp("Relative directory. Empty string is the workspace root.")),
            required = listOf("path"),
        ))
        .put(functionTool(
            name = "read_file",
            description = "Read a UTF-8 text file. Returns numbered lines.",
            properties = JSONObject()
                .put("path", stringProp("Relative file path."))
                .put("offset", intProp("1-based line number to start from. Default 1."))
                .put("limit", intProp("Maximum number of lines. Default 200.")),
            required = listOf("path"),
        ))
        .put(functionTool(
            name = "write_file",
            description = "Create or overwrite a UTF-8 text file. Parent directories are created.",
            properties = JSONObject()
                .put("path", stringProp("Relative file path."))
                .put("content", stringProp("Full file contents.")),
            required = listOf("path", "content"),
        ))
        .put(functionTool(
            name = "edit_file",
            description = "Replace one exact occurrence of old_string with new_string.",
            properties = JSONObject()
                .put("path", stringProp("Relative file path."))
                .put("old_string", stringProp("Exact text to replace. Must occur once."))
                .put("new_string", stringProp("Replacement text.")),
            required = listOf("path", "old_string", "new_string"),
        ))
        .put(functionTool(
            name = "search_files",
            description = "Search file contents under a directory for a substring.",
            properties = JSONObject()
                .put("path", stringProp("Relative directory. Empty string searches the whole workspace."))
                .put("query", stringProp("Substring to find. Case-insensitive.")),
            required = listOf("query"),
        ))
}

fun toolLabel(name: String): String = when (name) {
    "list_dir" -> "列出目錄"
    "read_file" -> "讀取檔案"
    "write_file" -> "寫入檔案"
    "edit_file" -> "修改檔案"
    "search_files" -> "搜尋"
    else -> name
}

private fun functionTool(
    name: String,
    description: String,
    properties: JSONObject,
    required: List<String>,
): JSONObject {
    val parameters = JSONObject()
        .put("type", "object")
        .put("properties", properties)
        .put("required", JSONArray(required))
    return JSONObject()
        .put("type", "function")
        .put(
            "function",
            JSONObject()
                .put("name", name)
                .put("description", description)
                .put("parameters", parameters),
        )
}

private fun stringProp(description: String): JSONObject {
    return JSONObject().put("type", "string").put("description", description)
}

private fun intProp(description: String): JSONObject {
    return JSONObject().put("type", "integer").put("description", description)
}
