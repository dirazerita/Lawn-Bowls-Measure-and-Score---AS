package com.jodmdia.bowlsmeasure.share

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.core.ads.AdPlacement
import com.jodmdia.bowlsmeasure.core.ads.LocalAds
import com.jodmdia.bowlsmeasure.core.ads.RewardResult
import com.jodmdia.bowlsmeasure.core.data.AppSettings
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.NoticeBar
import com.jodmdia.bowlsmeasure.core.ui.TeamColour
import com.jodmdia.bowlsmeasure.engine.score.Scorecard
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(card: Scorecard, settings: AppSettings, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val ads = LocalAds.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    val file = "bowls-" + LocalDate.ofEpochDay(card.settings.epochDay)
    val title = stringResource(R.string.share_card)

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch { try { block() } finally { busy = false } }
    }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)), containerColor = MaterialTheme.colorScheme.surface) {
        ShareChoices(
            busy, message, hasClub = settings.clubName.isNotBlank() || settings.hasClubLogo,
            onImage = {
                run {
                    val b = withContext(Dispatchers.Default) { ScorecardPainter(context, card).toBitmap() }
                    Sharing.shareImage(context, b, "$file.png", title)
                    onClose()
                }
            },
            onPdf = {
                run {
                    Sharing.sharePdf(context, "$file.pdf", title) { ScorecardPainter(context, card).writePdf(it) }
                    onClose()
                }
            },
            onClubPdf = {
                run {
                    if (activity == null) return@run
                    when (ads.showRewarded(activity, AdPlacement.CLUB_PDF)) {
                        // The reward callback is the only way to this line.
                        RewardResult.EARNED -> {
                            val club = ClubStyle(settings.clubName, TeamColour.of(settings.clubColour), TeamColour.of(settings.clubAccent), ClubLogo.load(context))
                            Sharing.sharePdf(context, "$file-club.pdf", title) { ScorecardPainter(context, card, club).writePdf(it) }
                            onClose()
                        }
                        RewardResult.NOT_EARNED -> message = R.string.club_pdf_closed
                        RewardResult.UNAVAILABLE -> message = R.string.club_pdf_none
                    }
                }
            },
        )
    }
}

@Composable
fun ShareChoices(busy: Boolean, message: Int?, hasClub: Boolean, onImage: () -> Unit, onPdf: () -> Unit, onClubPdf: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
        Text(stringResource(R.string.share_card), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.dp))
        BoardButton(stringResource(R.string.share_image), onImage, Modifier.fillMaxWidth(), ButtonRole.BOARD, UiR.drawable.ic_image, !busy)
        Spacer(Modifier.height(10.dp))
        BoardButton(stringResource(R.string.share_pdf), onPdf, Modifier.fillMaxWidth(), ButtonRole.BOARD, UiR.drawable.ic_pdf, !busy)
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.club_pdf_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(if (hasClub) R.string.club_pdf_detail else R.string.club_pdf_setup), Modifier.padding(top = 4.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BoardButton(stringResource(R.string.club_pdf_button), onClubPdf, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_pdf, !busy && hasClub)
        if (message != null) NoticeBar(stringResource(message), Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(24.dp))
    }
}
