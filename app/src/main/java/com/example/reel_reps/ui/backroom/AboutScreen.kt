package com.example.reel_reps.ui.backroom

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.SubPageList

/** What the app is, and where its data comes from: `tools/exercise-source/README.md` and the roster's `sources`. */
@Composable
fun AboutScreen(stripe: AwningStripe, onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    SubPageList("About", stripe, onBack) {
        item {
            Plate("Reel Reps", "Version $version") {
                Paragraph("The more you gym, the more you fish.")
            }
        }
        item {
            Plate("Your data") {
                Paragraph("Everything is stored on this phone, and in the backup and export files you save yourself. The app sends nothing anywhere: no account, no server, no internet.")
            }
        }
        item {
            Plate("Exercise library") {
                Paragraph("From free-exercise-db by yuhonas on GitHub, a re-worked version of wrkout/exercises.json, with some exercises added for this app.")
                Paragraph("The exercise data is in the public domain under The Unlicense (unlicense.org). Its pictures are not used.")
            }
        }
        item {
            Plate("Animal facts") {
                fishBaseCredit.forEach { Paragraph(it) }
                Paragraph("Facts on the animals that are not fish, and some on fish, come from:")
                otherSources.forEach { Paragraph(it) }
            }
        }
    }
}

@Composable
internal fun Plate(title: String, subtitle: String? = null, content: @Composable () -> Unit) =
    PixelPanel(Modifier.artColumn().padding(horizontal = 16.dp)) {
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 12.dp)) {
            PixelText(title, PixelType.m, Modifier.semantics { heading() })
            if (subtitle != null) PixelText(subtitle, PixelType.s.copy(color = Pal.brown))
            content()
        }
    }

@Composable
internal fun Paragraph(text: String) = PixelText(text, PixelType.s, Modifier.padding(top = 6.dp))
