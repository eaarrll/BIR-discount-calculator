package com.example.network

import android.util.Log
import com.example.data.model.ReceiptItem
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null
)

@JsonClass(generateAdapter = true)
data class GeminiInlineData(
    val mimeType: String,
    val data: String // Base64 encoding
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>,
    val role: String = "user"
)

@JsonClass(generateAdapter = true)
data class GeminiConfig(
    val responseMimeType: String? = null,
    val temperature: Double? = null
)

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiConfig? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>?
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent?
)

interface GeminiApi {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiService {
    private const val TAG = "GeminiService"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .connectTimeout(45, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val api: GeminiApi = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GeminiApi::class.java)

    /**
     * Performs receipt scanning by sending an image (Base64) to Gemini 3.5-flash
     * to parse and return a list of parsed ReceiptItem objects.
     */
    suspend fun scanReceipt(
        apiKey: String,
        base64Image: String,
        mimeType: String
    ): List<ReceiptItem> {
        val prompt = """
            You are an expert cashier assistant and BIR tax auditor in the Philippines.
            Analyze this photo of a shopping or restaurant receipt.
            Extract all the line items purchased.
            For each item, determine:
            1. Name of the item.
            2. Unit price or total price for the item row.
            3. Quantity purchased.
            4. isVatable (Boolean): True if 12% Value Added Tax is normally applied in the Philippines. Standard items are Vatable (true). Fresh raw agricultural food (fresh meat, seafood, fruits, vegetables, eggs), medicines/drugs, and educational materials are VAT-exempt (false).
            5. isDiscountable (Boolean): True if it qualifies for the 20% Senior Citizen or PWD discount. Items for personal, exclusive consumption like individual food portions, medicines, medical supplies, and dental/medical services are discountable (true). Items representing bulk boxes, alcohol, tobacco, cosmetics, clothing/toys, or luxury non-essential items are NOT discountable (false).
            
            Return ONLY a valid JSON array format, with absolutely no markdown wrapping, no ```json formatting, and no other text before or after, like this:
            [
              {"name": "Item Description", "price": 150.0, "quantity": 1, "isVatable": true, "isDiscountable": true}
            ]
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(
                    parts = listOf(
                        GeminiPart(text = prompt),
                        GeminiPart(inlineData = GeminiInlineData(mimeType = mimeType, data = base64Image))
                    )
                )
            ),
            generationConfig = GeminiConfig(
                responseMimeType = "application/json",
                temperature = 0.1
            )
        )

        try {
            val response = api.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: throw Exception("No response text from Gemini API")

            Log.d(TAG, "Raw Response JSON: $jsonText")

            // Clean JSON string just in case
            val cleanJson = jsonText.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val listType = Types.newParameterizedType(List::class.java, ReceiptItem::class.java)
            val adapter = moshi.adapter<List<ReceiptItem>>(listType)
            return adapter.fromJson(cleanJson) ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning receipt with Gemini", e)
            throw e
        }
    }

    /**
     * Fallback demo query to populate receipt items when no image is uploaded.
     */
    suspend fun generateMockReceiptItems(apiKey: String): List<ReceiptItem> {
        val prompt = """
            Generate 4 mock receipt items typically bought at a Philippine restaurant or supermarket.
            Make a realistic mix of:
            - Some vatable and discountable items (e.g. 1 Single Meals, Php 180.0 each)
            - Some vatable but non-discountable items (e.g. 1 Premium Soft Drinks or shared appetizer, Php 95.0 each)
            - Some non-vatable but discountable items (e.g. 1 Prescribed Vitamin capsule, Php 45.0 each, which is VAT-exempt and discountable)
            
            Return ONLY a valid JSON array of these 4 items. No markdown wrapping or other text:
            [
              {"name": "Item Name", "price": 150.0, "quantity": 1, "isVatable": true, "isDiscountable": true}
            ]
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(
                    parts = listOf(
                        GeminiPart(text = prompt)
                    )
                )
            ),
            generationConfig = GeminiConfig(
                responseMimeType = "application/json",
                temperature = 0.7
            )
        )

        val response = api.generateContent(apiKey, request)
        val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            ?: throw Exception("No response text from Gemini API")

        val cleanJson = jsonText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val listType = Types.newParameterizedType(List::class.java, ReceiptItem::class.java)
        val adapter = moshi.adapter<List<ReceiptItem>>(listType)
        return adapter.fromJson(cleanJson) ?: emptyList()
    }
}
