package de.nicolasmahn.momentum.gallery

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.app.destination
import de.nicolasmahn.momentum.core.ui.LocalTrackerIdentity
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumCard
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.core.ui.theme.enableDarkEdgeToEdge

/**
 * Debug-only launcher for the component gallery. It hosts the real shared components with fake
 * local state so specimens can be clicked on an emulator without touching any repository.
 */
class GalleryActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        setContent { GalleryScreen() }
    }
}

@Composable
internal fun GalleryScreen() {
    var openSectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var window by rememberSaveable { mutableStateOf<AdaptiveExample?>(null) }
    var mo by rememberSaveable { mutableStateOf<MoPage?>(null) }
    val openSection = openSectionId?.let(::gallerySection)

    WorkoutTrackerTheme {
        // Each task of Mo's wears the look it was built with, as the app shows it before a view stores its own.
        CompositionLocalProvider(LocalTrackerIdentity provides { ref -> demoTrackerIdentity(ref) }) {
            Surface(color = MaterialTheme.colorScheme.background) {
                window?.let { example ->
                    BackHandler { window = null }
                    AdaptiveSpecimen(example, onDone = { window = null })
                    return@Surface
                }
                mo?.let { page ->
                    BackHandler { mo = null }
                    MoPageScreen(page)
                    return@Surface
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (openSection == null) {
                        GalleryIndex(onOpen = { openSectionId = it.id }, onWindow = { window = it }, onMo = { mo = it })
                    } else {
                        BackHandler { openSectionId = null }
                        GallerySectionScreen(
                            section = openSection,
                            onBack = { openSectionId = null },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryIndex(onOpen: (GallerySection) -> Unit, onWindow: (AdaptiveExample) -> Unit, onMo: (MoPage) -> Unit) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MoPage.entries.forEach { page ->
            MomentumButton(
                text = page.title,
                onClick = { onMo(page) },
                modifier = Modifier.fillMaxWidth(),
                variant = MomentumButtonVariant.Secondary,
            )
        }
        gallerySections.forEach { section ->
            GalleryIndexRow(section = section, onClick = { onOpen(section) })
        }
        AdaptiveExample.entries.forEach { example ->
            MomentumButton(
                text = example.title,
                onClick = { onWindow(example) },
                modifier = Modifier.fillMaxWidth(),
                variant = MomentumButtonVariant.Secondary,
            )
        }
        DemoDataPanel(modifier = Modifier.padding(top = 20.dp))
    }
}

@Composable
private fun GalleryIndexRow(section: GallerySection, onClick: () -> Unit) {
    val identity = when (section) {
        GallerySection.Generic -> null
        is GallerySection.View -> viewIdentities(section.destination).first()
    }
    MomentumCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = identity?.icon ?: Icons.Rounded.Widgets,
                contentDescription = null,
                tint = identity?.colors?.accent ?: MaterialTheme.colorScheme.onSurface,
            )
            Text(text = section.title, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun GallerySectionScreen(section: GallerySection, onBack: () -> Unit) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MomentumButton(
                text = "Back",
                onClick = onBack,
                variant = MomentumButtonVariant.Quiet,
            )
            Text(text = section.title, style = MaterialTheme.typography.titleLarge)
        }
        SpecimenList(gallerySpecimens(section))
    }
}
