package com.vmtt.podsfake.repository

import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.data.apple.AppleCache
import com.vmtt.podsfake.database.apple.AppleDao
import com.vmtt.podsfake.database.apple.AppleEntity
import com.vmtt.podsfake.core.devices.AppleMetadata
import com.vmtt.podsfake.core.devices.AppleSettings
import com.vmtt.podsfake.core.devices.AppleState

//private const val TAG = "AppleRepository"
class AppleRepository(
    private val dao: AppleDao,
) {
    suspend fun load(macAddress: MacAddress): AppleEntity? {
//        Log.d(TAG, "Loading AppleEntity for $macAddress")
        val entity = dao.get(macAddress)
//        Log.i(TAG, "Loaded AppleEntity for $macAddress: $entity")
        return entity
    }

    suspend fun saveSettings(macAddress: MacAddress, settings: AppleSettings) {
//        Log.d(TAG, "Saving AppleSettings for $macAddress: $settings")
        dao.updateSettings(macAddress, settings)
//        Log.i(TAG, "Saved AppleSettings for $macAddress: $settings")
    }

    suspend fun saveMetadata(macAddress: MacAddress, metadata: AppleMetadata) {
//        Log.d(TAG, "Saving AppleMetadata for $macAddress: $metadata")
        dao.updateMetadata(macAddress, metadata)
//        Log.i(TAG, "Saved AppleMetadata for $macAddress: $metadata")
    }

    suspend fun saveCache(macAddress: MacAddress, cache: AppleCache) {
//        Log.d(TAG, "Saving AppleCache for $macAddress: $cache")
        dao.saveCache(macAddress, cache)
//        Log.i(TAG, "Saved AppleCache for $macAddress: $cache")
    }

    suspend fun saveCacheFromState(macAddress: MacAddress, state: AppleState) {
//        Log.d(TAG, "Saving AppleCache from AppleState for ${macAddress.toRedactedString()}")
        val cache = try {
            AppleCache(
                capabilities = state.capabilities,
                magicKeys = state.magicKeys,
                controlStates = state.controlStates,
            )
        } catch (e: Exception) {
//            Log.e(TAG, "Failed to create AppleCache from AppleState for ${macAddress.toRedactedString()}", e)
            return
        }

        saveCache(macAddress, cache)
//        Log.i(TAG, "Saved AppleCache from AppleState for ${macAddress.toRedactedString()}: $cache")
    }
}
