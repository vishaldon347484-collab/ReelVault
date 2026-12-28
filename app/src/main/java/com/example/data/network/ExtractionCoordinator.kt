package com.example.data.network

import com.example.data.local.PreferencesRepository
import com.example.data.model.EndpointTestResult
import com.example.data.model.ExtractionErrorType
import com.example.data.model.ExtractionMode
import com.example.data.model.ExtractionResult

class ExtractionCoordinator(
    private val preferencesRepository: PreferencesRepository,
    private val selfHostedApiClient: SelfHostedApiClient,
    private val nativeInstagramParser: NativeInstagramParser
) {

    suspend fun inspect(rawInput: String): ExtractionResult {
        if (InstagramUrlValidator.isStoryUrl(rawInput)) {
            return ExtractionResult.Failure(
                type = ExtractionErrorType.PRIVATE_OR_UNAVAILABLE,
                message = "Instagram Stories are not supported. Paste a public Reel (/reel/), post (/p/), or video (/tv/) link.",
                canTryCustomApi = false
            )
        }

        val parsed = InstagramUrlValidator.parse(rawInput)
            ?: return ExtractionResult.Failure(
                type = ExtractionErrorType.INVALID_URL,
                message = "Paste a valid Instagram link containing /reel/, /p/, or /tv/.",
                canTryCustomApi = false
            )

        val prefs = preferencesRepository.current()
        val hasCustomApi = InstagramUrlValidator.isValidApiBaseUrl(prefs.customApiBaseUrl)

        return when (prefs.extractionMode) {
            ExtractionMode.SELF_HOSTED_ONLY -> {
                if (!hasCustomApi) {
                    ExtractionResult.Failure(
                        type = ExtractionErrorType.API_UNREACHABLE,
                        message = "No self-hosted API URL configured yet. Add your riad-azz endpoint in Settings or switch to Auto Fallback.",
                        canTryCustomApi = true
                    )
                } else {
                    selfHostedApiClient.fetchFromApi(prefs.customApiBaseUrl, parsed)
                }
            }

            ExtractionMode.BUILTIN_ONLY -> {
                nativeInstagramParser.parsePublicPost(parsed)
            }

            ExtractionMode.AUTO -> {
                if (hasCustomApi) {
                    val apiResult = selfHostedApiClient.fetchFromApi(prefs.customApiBaseUrl, parsed)
                    if (apiResult is ExtractionResult.Success) {
                        return apiResult
                    }
                    // Fallback transparently to built-in parser
                    val nativeResult = nativeInstagramParser.parsePublicPost(parsed)
                    if (nativeResult is ExtractionResult.Success) nativeResult else apiResult
                } else {
                    nativeInstagramParser.parsePublicPost(parsed)
                }
            }
        }
    }

    suspend fun testCustomApi(baseUrl: String): EndpointTestResult {
        return selfHostedApiClient.testEndpoint(baseUrl)
    }
}
