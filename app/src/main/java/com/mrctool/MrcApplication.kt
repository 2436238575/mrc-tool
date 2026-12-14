package com.mrctool

import android.app.Application
import com.mrctool.data.AppContainer

class MrcApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
