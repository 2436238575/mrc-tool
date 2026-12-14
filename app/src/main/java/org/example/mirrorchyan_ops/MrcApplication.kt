package org.example.mirrorchyan_ops

import android.app.Application
import org.example.mirrorchyan_ops.data.AppContainer

class MrcApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
