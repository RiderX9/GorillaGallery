package com.gorilla.gallery.data.work

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gorilla.gallery.data.db.AppDatabase
import com.gorilla.gallery.data.db.ObjectIndexResult
import com.gorilla.gallery.data.model.MediaType
import com.gorilla.gallery.data.ml.OnDeviceObjectDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class ObjectDetectionWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val database = AppDatabase.get(applicationContext)
        val objectDao = database.objectIndexDao()
        val indexed = objectDao.indexedImagePaths()
        val candidates = queryImageUris(database, indexed, MAX_IMAGES_PER_RUN)
        Log.i(TAG, "Object detection pass found ${candidates.size} candidates; already indexed=${indexed.size}")
        if (candidates.isEmpty()) return@withContext Result.success()

        val detector = OnDeviceObjectDetector(applicationContext)
        var processed = 0
        var empty = 0
        var failed = 0

        try {
            for (uri in candidates) {
                coroutineContext.ensureActive()
                val imagePath = uri.toString()
                runCatching {
                    val objects = detector.detect(uri)
                    val result = ObjectIndexResult(
                        objects = objects.map {
                            com.gorilla.gallery.data.db.DetectedObject(
                                label = it.label,
                                confidence = it.confidence,
                            )
                        },
                    )
                    objectDao.upsert(imagePath, result)
                    if (result.objects.isNotEmpty()) {
                        processed++
                    } else {
                        empty++
                    }
                }.onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    failed++
                    Log.w(TAG, "Object detection failed for $imagePath", error)
                }
            }
        } finally {
            detector.close()
        }

        Log.i(TAG, "Object detection pass saved processed=$processed empty=$empty failed=$failed")
        if (candidates.size >= MAX_IMAGES_PER_RUN && (processed + empty) > 0) Result.retry() else Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "offline_object_detection"
        private const val INITIAL_WORK_NAME = "offline_object_detection_initial"
        private const val MAX_IMAGES_PER_RUN = 75
        private const val TAG = "ObjectDetectionWorker"

        fun enqueue(context: Context) {
            enqueueUnique(context, INITIAL_WORK_NAME, requiresIdle = false, initialDelaySeconds = 10L)
            enqueueUnique(context, UNIQUE_WORK_NAME, requiresIdle = true)
        }

        private fun enqueueUnique(
            context: Context,
            workName: String,
            requiresIdle: Boolean,
            initialDelaySeconds: Long = 0L,
        ) {
            val constraintsBuilder = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                .setRequiresCharging(true)
            if (requiresIdle) {
                constraintsBuilder.setRequiresDeviceIdle(true)
            }

            val requestBuilder = OneTimeWorkRequestBuilder<ObjectDetectionWorker>()
                .setConstraints(constraintsBuilder.build())
            if (initialDelaySeconds > 0L) {
                requestBuilder.setInitialDelay(initialDelaySeconds, java.util.concurrent.TimeUnit.SECONDS)
            }
            val request = requestBuilder.build()

            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(workName, ExistingWorkPolicy.KEEP, request)
            }
        }
    }
}

suspend private fun queryImageUris(
    database: AppDatabase,
    indexedPaths: Set<String>,
    limit: Int,
): List<Uri> {
    return database.mediaDao()
        .getAll()
        .asSequence()
        .filter { it.type == MediaType.IMAGE.name }
        .map { it.toItem(isFavorite = false).uri }
        .filter { it.toString() !in indexedPaths }
        .take(limit)
        .toList()
}
