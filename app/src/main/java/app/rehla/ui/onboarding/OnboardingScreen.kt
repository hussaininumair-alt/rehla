package app.rehla.ui.onboarding

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.designsystem.NotoSansArabic
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Radius
import app.rehla.core.designsystem.BrandMark
import app.rehla.core.designsystem.LogoLatin
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.core.designsystem.Space
import app.rehla.data.prefs.AsrMethod
import app.rehla.data.repo.CatalogStatus
import app.rehla.data.repo.Curation
import app.rehla.ui.LocalApp
import app.rehla.ui.common.ErrorState
import app.rehla.ui.common.FilterPill
import app.rehla.ui.common.Placeholder
import app.rehla.ui.common.PrimaryButton
import app.rehla.ui.common.ReciterAvatar
import app.rehla.ui.common.SecondaryButton
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel
import app.rehla.ui.prayer.LocateMessage
import app.rehla.ui.prayer.LocateState
import app.rehla.ui.prayer.LocationPicker
import app.rehla.ui.prayer.MethodList
import app.rehla.ui.prayer.PrayerViewModel
import app.rehla.ui.settings.applyLanguage
import app.rehla.ui.settings.currentLanguageTag
import java.util.Locale

private enum class Step { Welcome, Language, Name, Reciters, Location, Method, Ready }

@Composable
fun OnboardingScreen(onFinished: () -> Unit, prayerVm: PrayerViewModel = hiltViewModel()) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var choosingCity by rememberSaveable { mutableStateOf(false) }
    val step = Step.entries[stepIndex]
    fun next() { stepIndex = (stepIndex + 1).coerceAtMost(Step.entries.lastIndex) }
    fun back() { if (choosingCity) choosingCity = false else if (stepIndex > 0) stepIndex-- }
    BackHandler(enabled = stepIndex > 0 || choosingCity) { back() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 6 * dir } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(240)) { -it / 8 * dir } + fadeOut(tween(200)))
            },
            label = "onboarding",
        ) { s ->
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                if (s != Step.Welcome && s != Step.Ready) StepDots(s.ordinal - 1, Step.entries.size - 2)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                        when (s) {
                            Step.Welcome -> Welcome(::next)
                            Step.Language -> Language(::next)
                            Step.Name -> NameStep(::next)
                            Step.Reciters -> Reciters(::next)
                            Step.Location -> if (choosingCity) {
                                LocationPicker(prayerVm, onChosen = { choosingCity = false; next() }) {
                                    StepTitle(stringResource(R.string.choose_city), null)
                                }
                            } else LocationStep(prayerVm, onNext = ::next, onChooseCity = { choosingCity = true })
                            Step.Method -> MethodStep(prayerVm, ::next)
                            Step.Ready -> Ready(onFinished)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepDots(index: Int, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = Space.m, bottom = Space.xs), horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            Box(Modifier.padding(horizontal = 3.dp).height(4.dp).width(if (i == index) 22.dp else 8.dp).clip(CircleShape)
                .background(if (i <= index) MaterialTheme.colorScheme.onSurface else Rehla.colors.hairline))
        }
    }
}

@Composable
private fun StepTitle(title: String, body: String?) {
    Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.l)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        if (body != null) {
            Spacer(Modifier.height(Space.xs))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = Rehla.colors.textSecondary)
        }
    }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(Space.gutter), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        BrandMark(104.dp, animate = true)
        Spacer(Modifier.height(Space.l))
        LogoLatin(30.dp)
        Spacer(Modifier.height(Space.m))
        Text(stringResource(R.string.welcome_tagline), style = MaterialTheme.typography.titleMedium, color = Rehla.colors.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1.2f))
        PrimaryButton(stringResource(R.string.begin), onNext, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Space.m))
    }
}

@Composable
private fun Language(onNext: () -> Unit) {
    val current = remember { currentLanguageTag().ifEmpty { Locale.getDefault().language } }
    Column(Modifier.fillMaxSize()) {
        StepTitle(stringResource(R.string.onboarding_language_title), stringResource(R.string.onboarding_language_body))
        listOf("en" to "English", "ar" to "العربية").forEach { (tag, label) ->
            val selected = current.startsWith(tag)
            Surface(
                onClick = { if (!selected) applyLanguage(tag) },
                shape = MaterialTheme.shapes.medium,
                color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = 6.dp).height(64.dp),
            ) {
                Row(Modifier.padding(horizontal = Space.l), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.titleLarge, fontFamily = if (tag == "ar") NotoSansArabic else null, modifier = Modifier.weight(1f))
                    if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton(stringResource(R.string.continue_label), onNext, modifier = Modifier.fillMaxWidth().padding(Space.gutter))
    }
}

@Composable
private fun NameStep(onNext: () -> Unit) {
    val app = LocalApp.current
    val settings by app.settings.collectAsState()
    var name by rememberSaveable { mutableStateOf(settings?.userName.orEmpty()) }
    Column(Modifier.fillMaxSize()) {
        StepTitle(stringResource(R.string.onboarding_name_title), stringResource(R.string.onboarding_name_body))
        androidx.compose.material3.OutlinedTextField(
            value = name, onValueChange = { name = it.take(40) }, singleLine = true,
            placeholder = { Text(stringResource(R.string.onboarding_name_hint)) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { app.setUserName(name); onNext() }),
            shape = Radius.m,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter),
        )
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(Space.gutter), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onNext) { Text(stringResource(R.string.skip)) }
            Spacer(Modifier.weight(1f))
            PrimaryButton(stringResource(R.string.continue_label), { app.setUserName(name); onNext() }, enabled = name.isNotBlank())
        }
    }
}

@Composable
private fun Reciters(onNext: () -> Unit) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val status by app.catalogStatus.collectAsState()
    val favs by app.favoriteReciters.collectAsState()
    val arabic = isArabicUi()
    val featured = remember(catalog) { Curation.match(catalog?.reciters.orEmpty(), Curation.featured) }
    Column(Modifier.fillMaxSize()) {
        StepTitle(stringResource(R.string.onboarding_reciters_title), stringResource(R.string.onboarding_reciters_body))
        Box(Modifier.weight(1f)) {
            when {
                featured.isNotEmpty() -> LazyVerticalGrid(
                    GridCells.Adaptive(150.dp), contentPadding = PaddingValues(horizontal = Space.gutter, vertical = Space.xs),
                    horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    items(featured, key = { it.id }) { r ->
                        val selected = r.id in favs
                        Surface(
                            onClick = { app.toggleFavoriteReciter(r.id) }, shape = MaterialTheme.shapes.medium,
                            color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        ) {
                            Column(Modifier.padding(Space.s), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box {
                                    ReciterAvatar(r, 72.dp)
                                    if (selected) Box(
                                        Modifier.align(Alignment.BottomEnd).size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                                            .border(2.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                                }
                                Spacer(Modifier.height(Space.xs))
                                Text(r.name(arabic), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    r.recordings.map { recordingLabel(it) }.distinct().take(2).joinToString("\n"),
                                    style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary, textAlign = TextAlign.Center,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                catalog == null || status is CatalogStatus.Refreshing -> Column(Modifier.padding(Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    repeat(3) { Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) { repeat(2) { Placeholder(Modifier.weight(1f).height(150.dp)) } } }
                }
                else -> ErrorState(stringResource(R.string.onboarding_reciters_offline), onRetry = { app.refreshCatalog() })
            }
        }
        Row(Modifier.fillMaxWidth().padding(Space.gutter), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onNext) { Text(stringResource(R.string.skip)) }
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                if (favs.isEmpty()) stringResource(R.string.continue_label) else pluralStringResource(R.plurals.continue_with_n, favs.size, favs.size),
                onNext,
            )
        }
    }
}

@Composable
private fun LocationStep(vm: PrayerViewModel, onNext: () -> Unit, onChooseCity: () -> Unit) {
    val locate by vm.locate.collectAsState()
    val ui by vm.ui.collectAsState()
    val fallback = stringResource(R.string.current_location)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) vm.useCurrentLocation(fallback) { if (it) onNext() }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StepTitle(stringResource(R.string.onboarding_location_title), stringResource(R.string.location_rationale))
        Column(Modifier.padding(horizontal = Space.gutter)) {
            ui?.settings?.location?.let {
                Text(stringResource(R.string.location_set_to, it.name), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = Space.m))
            }
            PrimaryButton(
                stringResource(if (locate is LocateState.Locating) R.string.locating else R.string.use_my_location),
                onClick = {
                    if (vm.hasLocationPermission()) vm.useCurrentLocation(fallback) { if (it) onNext() }
                    else permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                },
                icon = Icons.Rounded.MyLocation, modifier = Modifier.fillMaxWidth(), enabled = locate !is LocateState.Locating,
            )
            Spacer(Modifier.height(Space.s))
            SecondaryButton(stringResource(R.string.choose_city), onChooseCity, icon = Icons.Rounded.Search, modifier = Modifier.fillMaxWidth())
            LocateMessage(locate)
            Spacer(Modifier.height(Space.l))
            Text(stringResource(R.string.location_optional_note), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textTertiary)
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(Space.gutter)) {
            TextButton(onClick = onNext) { Text(stringResource(if (ui?.settings?.location != null) R.string.continue_label else R.string.not_now)) }
        }
    }
}

@Composable
private fun MethodStep(vm: PrayerViewModel, onNext: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val s = ui?.settings ?: return
    val (suggested, suggestedAsr) = remember { PrayerViewModel.suggestedMethod(Locale.getDefault().country) }
    LaunchedEffect(Unit) {
        if (!s.methodChosen) { vm.setMethod(suggested); vm.setAsr(suggestedAsr) }
    }
    Column(Modifier.fillMaxSize()) {
        StepTitle(stringResource(R.string.onboarding_method_title), stringResource(R.string.onboarding_method_body))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            MethodList(s.method) { vm.setMethod(it) }
            Text(stringResource(R.string.asr_calculation), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = Space.gutter, end = Space.gutter, top = Space.l, bottom = Space.xs))
            Row(Modifier.padding(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                FilterPill(stringResource(R.string.asr_standard), s.asr == AsrMethod.Standard, { vm.setAsr(AsrMethod.Standard) })
                FilterPill(stringResource(R.string.asr_hanafi), s.asr == AsrMethod.Hanafi, { vm.setAsr(AsrMethod.Hanafi) })
            }
            Text(stringResource(R.string.asr_explainer), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textTertiary,
                modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs))
        }
        PrimaryButton(stringResource(R.string.continue_label), onNext, modifier = Modifier.fillMaxWidth().padding(Space.gutter))
    }
}

@Composable
private fun Ready(onFinished: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(Space.gutter), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        BrandMark(84.dp)
        Spacer(Modifier.height(Space.l))
        Text(stringResource(R.string.ready_title), style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Space.xs))
        Text(stringResource(R.string.ready_body), style = MaterialTheme.typography.bodyLarge, color = Rehla.colors.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1.2f))
        PrimaryButton(stringResource(R.string.start_listening), onFinished, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Space.m))
    }
}
