package sk.workalert

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class WorkAlertFolder(
    val id: String,
    val name: String,
    val parentId: String?
)

/** Local-only folder organization. It never changes group membership or server data. */
object WorkAlertFolders {
    private const val PREFS = "workalert_folders"
    private const val KEY_FOLDERS = "folders_json"
    private const val KEY_GROUP_FOLDER_PREFIX = "group_folder_"

    fun all(context: Context): List<WorkAlertFolder> {
        val json = preferences(context).getString(KEY_FOLDERS, "[]") ?: "[]"
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val name = item.optString("name").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val parent = item.opt("parentId")
                WorkAlertFolder(id, name, if (parent == null || parent == JSONObject.NULL) null else parent.toString())
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun find(context: Context, folderId: String?): WorkAlertFolder? =
        folderId?.let { id -> all(context).firstOrNull { it.id == id } }

    fun children(context: Context, parentId: String?): List<WorkAlertFolder> =
        all(context).filter { it.parentId == parentId }

    fun path(context: Context, folderId: String?): List<WorkAlertFolder> {
        val folders = all(context).associateBy { it.id }
        val result = mutableListOf<WorkAlertFolder>()
        val seen = mutableSetOf<String>()
        var current = folderId?.let(folders::get)
        while (current != null && seen.add(current.id)) {
            result.add(current)
            current = current.parentId?.let(folders::get)
        }
        return result.asReversed()
    }

    fun create(context: Context, name: String, parentId: String?): WorkAlertFolder? {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 40) return null
        val folders = all(context).toMutableList()
        if (parentId != null && folders.none { it.id == parentId }) return null
        val folder = WorkAlertFolder(UUID.randomUUID().toString(), cleanName, parentId)
        folders.add(folder)
        save(context, folders)
        return folder
    }

    fun groupFolder(context: Context, groupId: String): String? =
        preferences(context).getString(KEY_GROUP_FOLDER_PREFIX + groupId, null)
            ?.takeIf { id -> all(context).any { it.id == id } }

    fun moveGroup(context: Context, groupId: String, folderId: String?) {
        val edit = preferences(context).edit()
        if (folderId == null) edit.remove(KEY_GROUP_FOLDER_PREFIX + groupId)
        else if (all(context).any { it.id == folderId }) edit.putString(KEY_GROUP_FOLDER_PREFIX + groupId, folderId)
        edit.apply()
    }

    fun removeGroup(context: Context, groupId: String) {
        preferences(context).edit().remove(KEY_GROUP_FOLDER_PREFIX + groupId).apply()
    }

    fun groupsDirectlyIn(context: Context, folderId: String?, groups: List<WorkGroup>): List<WorkGroup> =
        groups.filter { groupFolder(context, it.groupId) == folderId }

    fun groupsInTree(context: Context, folderId: String, groups: List<WorkGroup>): List<WorkGroup> {
        val descendants = mutableSetOf(folderId)
        var added: Boolean
        do {
            added = false
            all(context).forEach { folder ->
                if (folder.parentId != null && folder.parentId in descendants && descendants.add(folder.id)) added = true
            }
        } while (added)
        return groups.filter { groupFolder(context, it.groupId)?.let(descendants::contains) == true }
    }

    fun rename(context: Context, folderId: String, name: String): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 40) return false
        val folders = all(context)
        if (folders.none { it.id == folderId }) return false
        save(context, folders.map { if (it.id == folderId) it.copy(name = cleanName) else it })
        return true
    }

    fun descendantIds(context: Context, folderId: String): Set<String> {
        val descendants = mutableSetOf(folderId)
        var added: Boolean
        do {
            added = false
            all(context).forEach { folder ->
                if (folder.parentId != null && folder.parentId in descendants && descendants.add(folder.id)) added = true
            }
        } while (added)
        return descendants
    }

    fun moveFolder(context: Context, folderId: String, parentId: String?): Boolean {
        val folders = all(context)
        val source = folders.firstOrNull { it.id == folderId } ?: return false
        if (parentId != null && folders.none { it.id == parentId }) return false
        if (parentId != null && parentId in descendantIds(context, folderId)) return false
        save(context, folders.map { if (it.id == folderId) source.copy(parentId = parentId) else it })
        return true
    }

    /** Deletes the folder tree and any local group-to-folder links inside it. */
    fun deleteTree(context: Context, folderId: String): Boolean {
        val ids = descendantIds(context, folderId)
        if (ids.isEmpty() || all(context).none { it.id == folderId }) return false
        save(context, all(context).filterNot { it.id in ids })
        val prefs = preferences(context)
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(KEY_GROUP_FOLDER_PREFIX) && prefs.getString(it, null)?.let(ids::contains) == true }
            .forEach(editor::remove)
        editor.apply()
        return true
    }

    /** Moves immediate groups and child folders, preserving each child folder's subtree. */
    fun moveContents(context: Context, folderId: String, destinationId: String?): Boolean {
        val folders = all(context)
        if (folders.none { it.id == folderId }) return false
        val descendants = descendantIds(context, folderId)
        if (destinationId != null && destinationId in descendants) return false
        if (destinationId != null && folders.none { it.id == destinationId }) return false
        val updated = folders.map { folder ->
            if (folder.parentId == folderId) folder.copy(parentId = destinationId) else folder
        }.filterNot { it.id == folderId }
        save(context, updated)
        val prefs = preferences(context)
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(KEY_GROUP_FOLDER_PREFIX) && prefs.getString(it, null) == folderId }
            .forEach { editor.putString(it, destinationId) }
        editor.apply()
        return true
    }
    private fun save(context: Context, folders: List<WorkAlertFolder>) {
        val array = JSONArray()
        folders.forEach { folder ->
            array.put(JSONObject()
                .put("id", folder.id)
                .put("name", folder.name)
                .put("parentId", folder.parentId ?: JSONObject.NULL))
        }
        preferences(context).edit().putString(KEY_FOLDERS, array.toString()).apply()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
