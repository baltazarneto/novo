package com.example.data.local

import com.example.data.model.BeatType
import com.example.data.model.CameraMotion
import com.example.data.model.CaptionMode
import com.example.data.model.CaptionStyle
import com.example.data.model.NicheCategory
import com.example.data.model.OverlayType
import com.example.data.model.SceneMood
import com.example.data.model.ShortsProject
import com.example.data.model.ShortsScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class ShortsRepository(private val dao: ShortsDao) {

    val projects: Flow<List<ShortsProject>> = dao.observeAll()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.IO)

    suspend fun saveProject(project: ShortsProject) = withContext(Dispatchers.IO) {
        dao.upsert(project.copy(updatedAt = System.currentTimeMillis()).toEntity())
    }

    suspend fun deleteProject(id: String) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    suspend fun getProjectCount(): Int = withContext(Dispatchers.IO) {
        dao.count()
    }

    suspend fun getById(id: String): ShortsProject? = withContext(Dispatchers.IO) {
        dao.getById(id)?.toDomain()
    }

    private fun ShortsProject.toEntity(): ShortsEntity {
        val array = JSONArray()
        scenes.forEach { scene ->
            array.put(
                JSONObject().apply {
                    put("id", scene.id)
                    put("index", scene.index)
                    put("beatType", scene.beatType.name)
                    put("narration", scene.narration)
                    put("visualPrompt", scene.visualPrompt)
                    put("mood", scene.mood.name)
                    put("cameraMotion", scene.cameraMotion.name)
                    put("overlayType", scene.overlayType.name)
                    put("highlightWord", scene.highlightWord)
                    put("durationSec", scene.durationSec.toDouble())
                    put("customImageUri", scene.customImageUri ?: JSONObject.NULL)
                    put("bannerText", scene.bannerText)
                }
            )
        }
        return ShortsEntity(
            id = id,
            title = title,
            topic = topic,
            nicheName = niche.name,
            captionStyleName = captionStyle.name,
            captionModeName = captionMode.name,
            speechRate = speechRate,
            speechPitch = speechPitch,
            captionYFraction = captionYFraction,
            scenesJson = array.toString(),
            isTemplateGenerated = isTemplateGenerated,
            lastExportPath = lastExportPath,
            updatedAt = updatedAt
        )
    }

    private fun ShortsEntity.toDomain(): ShortsProject {
        val scenesList = mutableListOf<ShortsScene>()
        runCatching {
            val array = JSONArray(scenesJson)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val customUri = if (obj.isNull("customImageUri")) null else obj.optString("customImageUri").ifBlank { null }
                scenesList.add(
                    ShortsScene(
                        id = obj.optString("id"),
                        index = obj.optInt("index", i),
                        beatType = enumOrDefault(obj.optString("beatType"), BeatType.PROBLEM),
                        narration = obj.optString("narration"),
                        visualPrompt = obj.optString("visualPrompt"),
                        mood = enumOrDefault(obj.optString("mood"), SceneMood.DESERT_DAY),
                        cameraMotion = enumOrDefault(obj.optString("cameraMotion"), CameraMotion.ZOOM_IN),
                        overlayType = enumOrDefault(obj.optString("overlayType"), OverlayType.NONE),
                        highlightWord = obj.optString("highlightWord"),
                        durationSec = obj.optDouble("durationSec", 4.5).toFloat(),
                        customImageUri = customUri,
                        bannerText = obj.optString("bannerText")
                    )
                )
            }
        }
        return ShortsProject(
            id = id,
            title = title,
            topic = topic,
            niche = enumOrDefault(nicheName, NicheCategory.INFILTRATION),
            captionStyle = enumOrDefault(captionStyleName, CaptionStyle.CAMEL_WHITE),
            captionMode = enumOrDefault(captionModeName, CaptionMode.ONE_WORD),
            speechRate = speechRate,
            speechPitch = speechPitch,
            captionYFraction = captionYFraction,
            scenes = scenesList,
            isTemplateGenerated = isTemplateGenerated,
            lastExportPath = lastExportPath,
            updatedAt = updatedAt
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T {
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }
}
