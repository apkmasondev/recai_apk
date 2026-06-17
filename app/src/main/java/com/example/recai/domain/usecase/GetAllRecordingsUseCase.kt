package com.example.recai.domain.usecase

import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.entity.RecordingEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetAllRecordingsUseCase @Inject constructor(
    private val recordingDao: RecordingDao
) {
    operator fun invoke(): Flow<List<RecordingEntity>> {
        return recordingDao.getAllRecordings()
    }
}
