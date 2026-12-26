package com.amarpomo.app

import android.app.Application

class AmarPomoApplication : Application() {
    /** Manual DI graph for the whole process. */
    val container: AppContainer by lazy { AppContainer(this) }
}
