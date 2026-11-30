package org.cowpedia.app

import android.content.Context
import androidx.core.content.FileProvider
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.io.IOException
import org.cowpedia.app.feature.updates.ReleaseUpdates

// Android and WorkManager use these class names for the provider and existing scheduled jobs.
class UpdateFileProvider : FileProvider()

class ReleaseWorker(c: Context, params: WorkerParameters) : Worker(c, params) {
    override fun doWork(): Result = try {
        ReleaseUpdates.check(applicationContext)
        Result.success()
    } catch (failure: IOException) {
        android.util.Log.w("CowPediaUpdate", "Release check deferred", failure)
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    } catch (failure: IllegalArgumentException) {
        android.util.Log.w("CowPediaUpdate", "Release validation failed", failure)
        Result.failure()
    } catch (_: org.json.JSONException) {
        Result.failure()
    }
}
