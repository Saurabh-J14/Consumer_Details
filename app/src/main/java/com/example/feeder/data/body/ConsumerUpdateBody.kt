package com.example.feeder.data.body

data class ConsumerUpdateBody(
    val ConsumerNumber: String,
    val MeterNumber: String,
    val FeederId: String,
    val Feeder_Name: String,
    val Substation_Name: String,
    val PhaseDesignation: String,
    val Voltage: String,
    val DTCName: String,
    val DTCCode: String,
    val Latitude: String,
    val Longitude: String,
    val Location: String,
    val UserID: String,
    val SanctionedLoad: String,
    val MobileNo: String,
    val CreatedOn: String
)
