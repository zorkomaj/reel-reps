package com.example.reel_reps.ui.steps

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.steps.STEPS_PERMISSION
import com.example.reel_reps.steps.openHealthConnect
import com.example.reel_reps.ui.backroom.Paragraph
import com.example.reel_reps.ui.backroom.Plate
import com.example.reel_reps.ui.backroom.PlateButton
import com.example.reel_reps.ui.backroom.Problem
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.ProgressBar
import com.example.reel_reps.ui.shell.SubPageList

/** Access to the steps, and what is wrong if there are none. */
@Composable
fun StepsScreen(
    vm: StepsViewModel,
    stripe: AwningStripe,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val bait by vm.bait.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var notOpened by remember { mutableStateOf(false) }
    val ask = rememberStepsQuestion(vm::onAnswered)

    LifecycleResumeEffect(vm) {
        vm.refresh()
        onPauseOrDispose {}
    }

    fun act(action: StepsAction) = when (action) {
        StepsAction.ALLOW, StepsAction.ASK_AGAIN -> ask()
        StepsAction.TRY_AGAIN -> vm.tryAgain()
        StepsAction.OPEN_HEALTH_CONNECT -> notOpened = !openHealthConnect(context)
    }

    SubPageList("Steps", stripe, onBack) {
        item {
            when (val now = state) {
                is StepsUiState.Working -> TodayPlate(now.stepsToday, bait) { act(StepsAction.OPEN_HEALTH_CONNECT) }
                else -> messageFor(now)?.let { MessagePlate(it, ::act) }
            }
        }
        if (notOpened) item { Plate("Health Connect did not open") { Problem(WHERE_TO_ALLOW) } }
        item { RewardPlate() }
        item { PrivacyPlate() }
    }
}

/** Asks for the steps, once at a time: a second tap can come before the question covers the button. */
@Composable
private fun rememberStepsQuestion(onAnswered: (Boolean) -> Unit): () -> Unit {
    var open by remember { mutableStateOf(false) }
    val contract = remember { PermissionController.createRequestPermissionResultContract() }
    val launcher = rememberLauncherForActivityResult(contract) { granted ->
        open = false
        onAnswered(STEPS_PERMISSION in granted)
    }
    return {
        if (!open) {
            open = true
            try {
                launcher.launch(setOf(STEPS_PERMISSION))
            } catch (_: ActivityNotFoundException) {
                open = false
                onAnswered(false)
            }
        }
    }
}

@Composable
private fun MessagePlate(message: StepsMessage, onAction: (StepsAction) -> Unit) = Plate(message.title) {
    if (message.problem != null) Problem(message.problem)
    message.paragraphs.forEach { Paragraph(it) }
    message.actions.forEachIndexed { index, action ->
        PlateButton(action.label, { onAction(action) }, variant = if (index == 0) ButtonVariant.Go else ButtonVariant.Default)
    }
}

/** The steps panel of Today, UI spec 3.1, across the page, with what the steps have brought. */
@Composable
private fun TodayPlate(stepsToday: Int, bait: Int?, onOpenHealthConnect: () -> Unit) = Plate("Steps today") {
    Row(
        Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelSprite(PixelIcons.icon(Icon.boot), scale = 2)
        PixelText(stepsToday.grouped(), PixelType.l, maxLines = 1)
    }
    ProgressBar(baitProgress(stepsToday), Modifier.padding(top = 8.dp, bottom = 6.dp).fillMaxWidth(), Pal.amber)
    PixelText(nextBaitText(stepsToday), PixelType.s.copy(color = Pal.brown))
    Fact("Casts in the Open sea today", castsTodayText(stepsToday))
    if (bait != null) Fact("Bait in the box", "$bait")
    PlateButton(StepsAction.OPEN_HEALTH_CONNECT.label, onOpenHealthConnect)
}

@Composable
private fun Fact(label: String, value: String) = Row(
    Modifier.fillMaxWidth().padding(top = 6.dp).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    PixelText(label, PixelType.s.copy(color = Pal.brown), Modifier.weight(1f))
    PixelText(value, PixelType.s)
}

@Composable
internal fun RewardPlate() = Plate("What steps bring") { rewardTexts().forEach { Paragraph(it) } }

@Composable
internal fun PrivacyPlate() = Plate("Your steps stay here") { privacyTexts.forEach { Paragraph(it) } }
