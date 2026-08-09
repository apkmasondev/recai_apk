package com.example.recai.domain.usecase

import android.content.Context
import android.content.Intent
import com.example.recai.service.RecordingForegroundService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class StartRecordingUseCase @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    operator fun invoke() {
        val intent = Intent(context, RecordingForegroundService::class.java).apply {
            action = RecordingForegroundService.ACTION_START
        }
        context.startForegroundService(intent)
    }
}
