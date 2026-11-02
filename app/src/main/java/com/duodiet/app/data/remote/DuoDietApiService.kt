package com.duodiet.app.data.remote

import com.duodiet.app.data.model.*
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface DuoDietApiService {

    @GET("api/ai/status")
    suspend fun checkAiStatus(): AiHealthResponse

    @POST("api/ai/chat")
    suspend fun chatWithAi(
        @Body request: AiChatRequest
    ): AiChatResponse

    @POST("api/ai/detect-fridge")
    suspend fun detectFridge(
        @Body request: DetectFridgeRequest
    ): DetectFridgeResponse

    @POST("api/ai/scan-receipt")
    suspend fun scanReceipt(
        @Body request: ScanReceiptRequest
    ): ScanReceiptResponse

    @POST("api/ai/parse-recipe")
    suspend fun parseRecipe(
        @Body request: ParseRecipeRequest
    ): ParseRecipeResponse

    @GET("api/products/search")
    suspend fun searchProducts(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10
    ): OpenFoodSearchResponse

    @POST("api/products/recognize-ingredient")
    suspend fun recognizeIngredient(
        @Body request: RecognizeIngredientRequest
    ): RecognizeIngredientResponse

    @GET("api/openfoodfacts/test")
    suspend fun testOpenFoodFacts(): OpenFoodFactsTestResponse

    @GET("api/products/barcode/{barcode}")
    suspend fun getProductByBarcode(
        @retrofit2.http.Path("barcode") barcode: String
    ): RecognizeIngredientResponse
}
