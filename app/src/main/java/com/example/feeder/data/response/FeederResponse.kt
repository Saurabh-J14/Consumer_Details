package com.example.feeder.data.response

data class FeederResponse(
    val resCode: Int, // 200
    val resData: ResData,
    val resMessage: String // Success!
) {
    data class ResData(
        val `data`: List<String>
    )
}