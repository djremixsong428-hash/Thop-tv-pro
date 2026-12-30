package com.example.data.model

import androidx.compose.runtime.Immutable

/**
 * User-entered configuration for a standard Stalker Portal (Ministra) IPTV middleware endpoint.
 * Stored encrypted via Android Keystore in CredentialStore; never hardcoded.
 */
@Immutable
data class StalkerConfig(
    val portalUrl: String,
    val macAddress: String
)

data class StalkerCatalogResult(
    val channels: List<LiveChannel>,
    val categories: List<Category>
)
