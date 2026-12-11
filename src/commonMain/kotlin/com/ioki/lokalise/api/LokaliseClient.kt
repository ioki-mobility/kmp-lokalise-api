package com.ioki.lokalise.api

import com.ioki.lokalise.api.models.AllProjectsRequest
import com.ioki.lokalise.api.models.DownloadFilesAsyncResponse
import com.ioki.lokalise.api.models.DownloadFilesRequest
import com.ioki.lokalise.api.models.DownloadFilesResponse
import com.ioki.lokalise.api.models.Error
import com.ioki.lokalise.api.models.ErrorWrapper
import com.ioki.lokalise.api.models.RetrieveProjectResponse
import com.ioki.lokalise.api.models.AllProjectsResponse
import com.ioki.lokalise.api.models.RetrieveProcessResponse
import com.ioki.lokalise.api.models.UploadFileRequest
import com.ioki.lokalise.api.models.UploadFileResponse
import com.ioki.lokalise.api.models.toStringValues
import com.ioki.result.Result
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * The Lokalise object represents the Lokalise API reference.
 * Check it out [here](https://developers.lokalise.com/reference/lokalise-rest-api)
 */
interface Lokalise :
    LokaliseProjects,
    LokaliseFiles,
    LokaliseQueuedProcesses

interface LokaliseProjects {

    /**
     * Retrieve a project by id.
     * [Go to API docs](https://developers.lokalise.com/reference/retrieve-a-project)
     */
    suspend fun retrieveProject(projectId: String): Result<RetrieveProjectResponse, Error>

    /**
     * List all projects.
     * [Go to API docs](https://developers.lokalise.com/reference/list-all-projects)
     */
    suspend fun allProjects(params: AllProjectsRequest? = null): Result<AllProjectsResponse, Error>
}

interface LokaliseFiles {

    /**
     * Download files.
     * [Go to API docs](https://developers.lokalise.com/reference/download-files)
     */
    suspend fun downloadFiles(
        projectId: String,
        requestBody: DownloadFilesRequest,
    ): Result<DownloadFilesResponse, Error>

    /**
     * Download files (Async).
     * [Go to API docs](https://developers.lokalise.com/reference/download-files-async)
     */
    suspend fun downloadFilesAsync(
        projectId: String,
        requestBody: DownloadFilesRequest,
    ): Result<DownloadFilesAsyncResponse, Error>

    /**
     * Upload files.
     * [Go to API docs](https://developers.lokalise.com/reference/upload-a-file)
     */
    suspend fun uploadFile(projectId: String, requestBody: UploadFileRequest): Result<UploadFileResponse, Error>
}

interface LokaliseQueuedProcesses {

    /**
     * Retrieve a process.
     * [Go to API docs](https://developers.lokalise.com/reference/retrieve-a-process)
     */
    suspend fun retrieveProcess(projectId: String, processId: String): Result<RetrieveProcessResponse, Error>
}

/**
 * Creates a new [Lokalise] object.
 *
 * Set [maxRetriesOnTooManyRequests] to retry requests answered with 429 "Too many requests"
 * with an exponential delay. Retrying is disabled by default.
 * See also [API rate limits](https://developers.lokalise.com/reference/api-rate-limits)
 */
fun Lokalise(token: String, fullLoggingEnabled: Boolean = false, maxRetriesOnTooManyRequests: Int = 0): Lokalise =
    Lokalise(
        token = token,
        fullLoggingEnabled = fullLoggingEnabled,
        maxRetriesOnTooManyRequests = maxRetriesOnTooManyRequests,
        httpClientEngine = null,
    )

/**
 * Creates a new [Lokalise] object.
 */
internal fun Lokalise(
    token: String,
    fullLoggingEnabled: Boolean = false,
    maxRetriesOnTooManyRequests: Int = 0,
    httpClientEngine: HttpClientEngine? = null,
): Lokalise {
    val clientConfig: HttpClientConfig<*>.() -> Unit = {
        install(ContentNegotiation) {
            val json = Json {
                classDiscriminator = "type"
                ignoreUnknownKeys = true
            }
            json(json)
        }
        install(Logging) {
            level = if (fullLoggingEnabled) LogLevel.ALL else LogLevel.HEADERS
        }
        if (maxRetriesOnTooManyRequests > 0) {
            install(HttpRequestRetry) {
                noRetry()
                retryIf(maxRetriesOnTooManyRequests) { _, response ->
                    response.status == HttpStatusCode.TooManyRequests
                }
                exponentialDelay()
            }
        }

        defaultRequest {
            url("https://api.lokalise.com/api2/")
            contentType(ContentType.Application.Json)
            header("X-Api-Token", token)
        }
    }

    val client =
        if (httpClientEngine != null) {
            HttpClient(httpClientEngine, clientConfig)
        } else {
            HttpClient(clientConfig)
        }

    return LokaliseClient(client)
}

private class LokaliseClient(private val httpClient: HttpClient) : Lokalise {

    override suspend fun retrieveProject(projectId: String): Result<RetrieveProjectResponse, Error> = httpClient
        .get("projects/$projectId")
        .toResult()

    override suspend fun allProjects(params: AllProjectsRequest?): Result<AllProjectsResponse, Error> = httpClient
        .get("projects") {
            params?.toStringValues()?.let {
                url.parameters.appendAll(it)
            }
        }
        .toResult()

    override suspend fun downloadFiles(
        projectId: String,
        requestBody: DownloadFilesRequest,
    ): Result<DownloadFilesResponse, Error> = httpClient
        .post("projects/$projectId/files/download") { setBody(requestBody) }
        .toResult()

    override suspend fun downloadFilesAsync(
        projectId: String,
        requestBody: DownloadFilesRequest,
    ): Result<DownloadFilesAsyncResponse, Error> = httpClient
        .post("projects/$projectId/files/async-download") { setBody(requestBody) }
        .toResult()

    override suspend fun uploadFile(
        projectId: String,
        requestBody: UploadFileRequest,
    ): Result<UploadFileResponse, Error> = httpClient
        .post("projects/$projectId/files/upload") { setBody(requestBody) }
        .toResult()

    override suspend fun retrieveProcess(
        projectId: String,
        processId: String,
    ): Result<RetrieveProcessResponse, Error> = httpClient
        .get("projects/$projectId/processes/$processId")
        .toResult()
}

private suspend inline fun <reified T> HttpResponse.toResult(): Result<T, Error> = if (status.value in 200..299) {
    Result.Success(body<T>())
} else {
    Result.Failure(body<ErrorWrapper>().error)
}
