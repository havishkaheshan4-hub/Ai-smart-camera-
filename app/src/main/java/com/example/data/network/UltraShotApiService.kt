package com.example.data.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Streaming

interface UltraShotApiService {

    @Streaming
    @Multipart
    @POST("api/enhance")
    suspend fun enhanceImage(
        @Part image: MultipartBody.Part,
        @Part("mode") mode: RequestBody,
        @Part("upscale_4k") upscale4k: RequestBody,
        @Part("face_restore") faceRestore: RequestBody,
        @Part("fidelity") fidelity: RequestBody,
        @Part("denoise_level") denoiseLevel: RequestBody
    ): Response<ResponseBody>

    @GET("api/health")
    suspend fun checkHealth(): Response<ResponseBody>

    @GET("api/info")
    suspend fun getBackendInfo(): Response<ResponseBody>
}
