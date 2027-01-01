package com.jodmdia.bowlsmeasure

import android.app.Application
import com.jodmdia.bowlsmeasure.core.data.MatchRepository
import com.jodmdia.bowlsmeasure.core.data.PlayerRepository
import com.jodmdia.bowlsmeasure.track.AppScope
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@HiltAndroidApp
class BowlsApp : Application() {

    @Inject lateinit var matches: MatchRepository
    @Inject lateinit var players: PlayerRepository
    @Inject @AppScope lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            matches.purgeDeleted()
            players.purgeDeleted()
        }
    }
}
