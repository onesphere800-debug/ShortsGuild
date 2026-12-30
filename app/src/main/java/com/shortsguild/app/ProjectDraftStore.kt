package com.shortsguild.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ProjectDraft(
    val id: String,
    val title: String,
    val script: String,
    val imageUri: String?,
    val mode: String,
    val brandName: String,
    val updatedAt: Long
)

object ProjectDraftStore {
    private const val PREFS = "shortsguild_projects"
    private const val KEY = "projects"
    private const val MAX_PROJECTS = 50

    fun all(context: Context): List<ProjectDraft> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id")
                val title = item.optString("title")
                if (id.isBlank() || title.isBlank()) return@mapNotNull null
                ProjectDraft(
                    id = id,
                    title = title,
                    script = item.optString("script"),
                    imageUri = item.optString("imageUri").takeIf { it.isNotBlank() },
                    mode = item.optString("mode", "script"),
                    brandName = item.optString("brandName"),
                    updatedAt = item.optLong("updatedAt")
                )
            }.sortedByDescending { it.updatedAt }
        } catch (_: Exception) { emptyList() }
    }

    fun save(context: Context, draft: ProjectDraft) {
        val updated = (all(context).filterNot { it.id == draft.id } + draft)
            .sortedByDescending { it.updatedAt }
            .take(MAX_PROJECTS)
        val array = JSONArray()
        updated.forEach { project ->
            array.put(
                JSONObject()
                    .put("id", project.id)
                    .put("title", project.title)
                    .put("script", project.script)
                    .put("imageUri", project.imageUri ?: "")
                    .put("mode", project.mode)
                    .put("brandName", project.brandName)
                    .put("updatedAt", project.updatedAt)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }

    fun delete(context: Context, id: String) {
        val array = JSONArray()
        all(context).filterNot { it.id == id }.forEach { project ->
            array.put(
                JSONObject()
                    .put("id", project.id)
                    .put("title", project.title)
                    .put("script", project.script)
                    .put("imageUri", project.imageUri ?: "")
                    .put("mode", project.mode)
                    .put("brandName", project.brandName)
                    .put("updatedAt", project.updatedAt)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}
