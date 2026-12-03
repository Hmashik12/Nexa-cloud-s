package com.hmashik.nexacloud.data.repository

import com.hmashik.nexacloud.data.local.ActivityDao
import com.hmashik.nexacloud.data.local.DeviceDao
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.domain.model.ActivityEvent
import com.hmashik.nexacloud.domain.model.DeviceInfo
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthManager
import com.hmashik.nexacloud.firebase.database.FirebaseRtdbService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceRepository @Inject constructor(
    private val deviceDao: DeviceDao,
    private val activityDao: ActivityDao,
    private val preferencesDataStore: PreferencesDataStore,
    private val firebaseAuthManager: FirebaseAuthManager,
    private val rtdbService: FirebaseRtdbService
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDevices(): Flow<List<DeviceInfo>> = flow {
        emit(preferencesDataStore.getOrCreateDeviceId())
    }.flatMapLatest { currentId ->
        deviceDao.observeDevices().map { list ->
            list.map { it.toDomain(currentId) }
        }
    }

    fun observeRecentActivity(): Flow<List<ActivityEvent>> =
        activityDao.observeRecentActivity().map { list -> list.map { it.toDomain() } }

    suspend fun revokeDevice(deviceId: String): Result<Unit> {
        val uid = firebaseAuthManager.currentUid
            ?: return Result.failure(IllegalStateException("Not signed in to Firebase."))
        return runCatching {
            rtdbService.revokeDevice(uid, deviceId)
        }
    }

    suspend fun removeDevice(deviceId: String): Result<Unit> {
        val uid = firebaseAuthManager.currentUid
            ?: return Result.failure(IllegalStateException("Not signed in to Firebase."))
        return runCatching {
            rtdbService.removeDevice(uid, deviceId)
            deviceDao.deleteById(deviceId)
        }
    }
}
