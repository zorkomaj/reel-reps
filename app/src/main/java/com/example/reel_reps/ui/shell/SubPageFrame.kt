package com.example.reel_reps.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonBox
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType

/** From the screen's upper edge, which lies under the awning, to the first plate: UI spec 3.0. */
internal const val PAGE_TOP = 34

/** Lets the last thing on a page scroll clear of the life ring, which rises 28 into the screen. */
internal const val PAGE_BOTTOM = 28 + 20

/**
 * A page below one of the five screens, framed like the mockup's Fish page: Back in the awning, and
 * the bottom bar still there. The keyboard, when open, shortens [content] instead of covering it.
 */
@Composable
fun SubPageFrame(title: String, stripe: AwningStripe, onBack: () -> Unit, content: @Composable () -> Unit) =
    ScreenFrame(title, stripe, trailing = { BackButton(onBack) }) {
        Box(Modifier.fillMaxSize().aboveKeyboard()) { content() }
    }

/** A [SubPageFrame] around one scrolling list. */
@Composable
fun SubPageList(title: String, stripe: AwningStripe, onBack: () -> Unit, content: LazyListScope.() -> Unit) =
    SubPageFrame(title, stripe, onBack) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = PAGE_TOP.dp, bottom = PAGE_BOTTOM.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }

/** UI spec 2.2: the amber button of a page that was opened from another one, for its awning. */
@Composable
internal fun BackButton(onBack: () -> Unit) =
    ButtonBox(onBack, Modifier.height(36.dp), ButtonVariant.Sun, restShift = 0, sidePadding = 10.dp) { color ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelSprite(PixelIcons.icon(Icon.back, flat = true, mono = color), scale = 2)
            PixelText("Back", PixelType.s.copy(color = color), maxLines = 1)
        }
    }

/** The frame already leaves room for the bottom bar, which the keyboard covers. */
@Composable
private fun Modifier.aboveKeyboard(): Modifier {
    val keyboard = WindowInsets.ime
    val navigation = WindowInsets.navigationBars
    return layout { measurable, constraints ->
        val alreadyFree = navigation.getBottom(this) + SCREEN_ABOVE_NAVIGATION.dp.roundToPx()
        val covered = (keyboard.getBottom(this) - alreadyFree).coerceAtLeast(0)
        val height = (constraints.maxHeight - covered).coerceAtLeast(0)
        val page = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(page.width, constraints.maxHeight) { page.place(0, 0) }
    }
}
