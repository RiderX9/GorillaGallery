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
import com.gorilla.gallery.data.model.MediaType
import com.gorilla.gallery.data.ml.OnDeviceImageLabeler
import com.gorilla.gallery.data.ml.OnDeviceSelfieDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class ImageLabelingWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val database = AppDatabase.get(applicationContext)
        val labelDao = database.imageLabelDao()
        val faceDao = database.faceIndexDao()
        val labelIndexed = labelDao.indexedImagePaths()
        val faceIndexed = faceDao.indexedImagePaths()
        val candidates = queryImageUris(database, labelIndexed, faceIndexed, MAX_IMAGES_PER_RUN)
        Log.i(TAG, "Labeling pass found ${candidates.size} candidates; labels=${labelIndexed.size} faces=${faceIndexed.size} already indexed")
        if (candidates.isEmpty()) {
            return@withContext Result.success()
        }

        val labeler = OnDeviceImageLabeler(applicationContext)
        val selfieDetector = OnDeviceSelfieDetector(applicationContext)
        var processed = 0
        var facesProcessed = 0
        var empty = 0
        var failed = 0

        try {
            for (uri in candidates) {
                coroutineContext.ensureActive()
                val imagePath = uri.toString()
                runCatching {
                    if (imagePath !in labelIndexed) {
                        val tags = labeler.label(uri)
                        labelDao.upsert(imagePath, tags)
                        if (tags.isNotEmpty()) {
                            processed++
                        } else {
                            empty++
                        }
                    }
                    if (imagePath !in faceIndexed) {
                        val result = selfieDetector.detect(uri)
                        faceDao.upsert(imagePath, result)
                        facesProcessed++
                    }
                }.onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    failed++
                    Log.w(TAG, "Indexing failed for $imagePath", error)
                }
            }
        } finally {
            labeler.close()
            selfieDetector.close()
        }

        Log.i(TAG, "Labeling pass saved labels=$processed faces=$facesProcessed empty=$empty failed=$failed")
        if (candidates.size >= MAX_IMAGES_PER_RUN && (processed + empty + facesProcessed) > 0) Result.retry() else Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "offline_image_labeling"
        private const val INITIAL_WORK_NAME = "offline_image_labeling_initial"
        private const val MAX_IMAGES_PER_RUN = 75
        private const val TAG = "ImageLabelingWorker"

        fun enqueue(context: Context) {
            enqueueUnique(
                context = context,
                workName = INITIAL_WORK_NAME,
                requiresIdle = false,
                requiresCharging = false,
                policy = ExistingWorkPolicy.KEEP,
                initialDelaySeconds = 10L,
            )
            enqueueUnique(context, UNIQUE_WORK_NAME, requiresIdle = true)
            ObjectDetectionWorker.enqueue(context)
            TextRecognitionWorker.enqueue(context)
        }

        private fun enqueueUnique(
            context: Context,
            workName: String,
            requiresIdle: Boolean,
            requiresCharging: Boolean = true,
            policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP,
            initialDelaySeconds: Long = 0L,
        ) {
            val constraintsBuilder = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            if (requiresCharging) {
                constraintsBuilder.setRequiresCharging(true)
            }
            if (requiresIdle) {
                constraintsBuilder.setRequiresDeviceIdle(true)
            }

            val requestBuilder = OneTimeWorkRequestBuilder<ImageLabelingWorker>()
                .setConstraints(constraintsBuilder.build())
            if (initialDelaySeconds > 0L) {
                requestBuilder.setInitialDelay(initialDelaySeconds, java.util.concurrent.TimeUnit.SECONDS)
            }
            val request = requestBuilder.build()

            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(workName, policy, request)
            }
        }
    }
}

private suspend fun queryImageUris(
    database: AppDatabase,
    labelIndexedPaths: Set<String>,
    faceIndexedPaths: Set<String>,
    limit: Int,
): List<Uri> {
    return database.mediaDao()
        .getAll()
        .asSequence()
        .filter { it.type == MediaType.IMAGE.name }
        .map { it.toItem(isFavorite = false).uri }
        .filter {
            val path = it.toString()
            path !in labelIndexedPaths || path !in faceIndexedPaths
        }
        .take(limit)
        .toList()
}
