package com.example.myempty.myfetch

import java.util.concurrent.ConcurrentHashMap

object AppDataRepository {
    @Volatile var preloadedAppsResult: String? = null
    @Volatile var preloadedSystemAppsResult: String? = null
    
    // Global service reference so MainActivity and AppListActivity share one connection
    @Volatile var activeService: IMyFetchService? = null

    val iconCache = ConcurrentHashMap<String, String>()
}
