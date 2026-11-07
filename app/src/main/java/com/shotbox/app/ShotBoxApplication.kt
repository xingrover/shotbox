package com.shotbox.app

import android.app.Application
import com.shotbox.app.data.image.ImageStore
import com.shotbox.app.data.local.ShotBoxDatabase
import com.shotbox.app.data.repository.StoryboardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ShotBoxApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val repository: StoryboardRepository by lazy {
        StoryboardRepository(
            database = ShotBoxDatabase.getInstance(this),
            imageStore = ImageStore(this),
            appContext = this,
        )
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            repository.ensureSampleProject()
        }
    }
}
