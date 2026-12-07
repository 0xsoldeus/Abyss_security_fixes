package com.music.spine

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import timber.log.Timber

class ModuleManager {

    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val client by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) { json(json) }
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
            }
            expectSuccess = false
        }
    }

    private val loadedModules = mutableMapOf<String, LoadedModule>()

    data class LoadedModule(
        val module: SpineModule,
        val jsCode: String,
        val baseUrl: String,
    )

    suspend fun fetchIndex(sourceUrl: String): Result<List<SpineModule>> = withContext(Dispatchers.IO) {

        runCatching {
            val resp = client.get(sourceUrl)

            if (resp.status != HttpStatusCode.OK) {

                Log.e(TAG, "Spine operation failed; details omitted")
                throw Exception("HTTP ${resp.status.value} from $sourceUrl")
            }
            val body = resp.bodyAsText()


            val modules = ModuleIndex.parseModules(json, body)


            modules
        }.onFailure {
            Log.e(TAG, "Spine operation failed; details omitted")
        }
    }

    suspend fun loadModule(module: SpineModule, resolveBaseUrl: suspend (String) -> String = { it }): Result<LoadedModule> = withContext(Dispatchers.IO) {
        val cached = loadedModules[module.id]
        if (cached != null) {

            return@withContext Result.success(cached)
        }


        runCatching {
            val downloadUrl = if (module.download.startsWith("http")) {
                module.download
            } else {
                val base = resolveBaseUrl(module.download)
                "$base/${module.download}"
            }


            val resp = client.get(downloadUrl)

            if (resp.status != HttpStatusCode.OK) {

                Log.e(TAG, "Spine operation failed; details omitted")
                throw Exception("HTTP ${resp.status.value} downloading module ${module.id}")
            }
            val jsCode = resp.bodyAsText()
            val baseUrl = downloadUrl.substringBeforeLast("/")

            QuickJsExecutor.loadModule(module.id, jsCode, baseUrl).getOrThrow()

            val loaded = LoadedModule(module = module, jsCode = jsCode, baseUrl = baseUrl)
            loadedModules[module.id] = loaded


            loaded
        }.onFailure {
            Log.e(TAG, "Spine operation failed; details omitted")
        }
    }

    suspend fun searchTracks(
        loaded: LoadedModule,
        query: String,
        limit: Int = 50,
        settings: Map<String, String> = emptyMap(),
    ): Result<ModuleSearchResponse> = withContext(Dispatchers.IO) {
        val settingsJson = settings.entries.joinToString(",") { "\"${it.key}\":\"${it.value}\"" }
        val contextArg = "{settings:{value:{$settingsJson}}}"



        runCatching {
            val result = QuickJsExecutor.callExport(
                moduleId = loaded.module.id,
                functionName = "searchTracks",
                args = listOf("\"$query\"", limit.toString(), contextArg),
            ).getOrThrow()




            try {
                val parsed = json.decodeFromString<ModuleSearchResponse>(result)


                parsed
            } catch (e: Exception) {
                Log.e(TAG, "Spine operation failed; details omitted")
                throw e
            }
        }.onFailure {
            Log.e(TAG, "Spine operation failed; details omitted")
        }
    }

    suspend fun getStreamUrl(
        loaded: LoadedModule,
        trackId: String,
        settings: Map<String, String> = emptyMap(),
    ): Result<ModuleStreamResponse> = withContext(Dispatchers.IO) {
        val settingsJson = settings.entries.joinToString(",") { "\"${it.key}\":\"${it.value}\"" }
        val contextArg = "{settings:{value:{$settingsJson}}}"



        runCatching {
            val result = QuickJsExecutor.callExport(
                moduleId = loaded.module.id,
                functionName = "getTrackStreamUrl",
                args = listOf("\"$trackId\"", "\"\"", contextArg),
            ).getOrThrow()




            try {
                val parsed = json.decodeFromString<ModuleStreamResponse>(result)
                Log.d(TAG, "  ✓ Parsed stream response:")







                parsed
            } catch (e: Exception) {
                Log.e(TAG, "Spine operation failed; details omitted")
                throw e
            }
        }.onFailure {
            Log.e(TAG, "Spine operation failed; details omitted")
        }
    }

    fun unloadModule(moduleId: String) {
        loadedModules.remove(moduleId)
        QuickJsExecutor.unload(moduleId)

    }

    fun unloadAll() {
        loadedModules.clear()
        QuickJsExecutor.unloadAll()
        Log.d(TAG, "Unloaded all modules")
    }

    companion object {
        private const val TAG = "SpineDebug"
    }
}
