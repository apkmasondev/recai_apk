package com.example.recai.domain.usecase

import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.entity.RecordingEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class DeleteRecordingUseCase @Inject constructor(
    private val recordingDao: RecordingDao
) {
    suspend operator fun invoke(recording: RecordingEntity) {
        withContext(Dispatchers.IO) {
            // Najpierw usuwamy z bazy
            recordingDao.deleteRecording(recording)
            
            // Następnie usuwamy plik fizyczny
            val file = File(recording.filePath)
            if (file.exists()) {
                file.delete()
            }
        }
    }
}
