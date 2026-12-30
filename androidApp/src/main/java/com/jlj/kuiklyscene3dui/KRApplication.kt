package com.jlj.kuiklyscene3dui

import android.app.Application

class KRApplication : Application() {

    init {
        application = this
        DemoAndroidAssets.init(this)
    }

    companion object {
        lateinit var application: Application
    }
}
