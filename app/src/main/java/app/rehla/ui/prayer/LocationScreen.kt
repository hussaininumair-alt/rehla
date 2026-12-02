package app.rehla.ui.prayer

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.PrimaryButton
import app.rehla.ui.common.SecondaryButton
import app.rehla.ui.common.SectionHeader

/** Location chooser: device position, city search, or coordinates typed by hand. */
@Composable
fun LocationPicker(
    vm: PrayerViewModel,
    onChosen: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    header: @Composable () -> Unit = {},
) {
    val locate by vm.locate.collectAsState()
    val results by vm.results.collectAsState()
    val searching by vm.searching.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var manual by rememberSaveable { mutableStateOf(false) }
    val fallback = stringResource(R.string.current_location)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) vm.useCurrentLocation(fallback) { if (it) onChosen() }
    }

    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item { header() }
        item {
            Column(Modifier.padding(horizontal = Space.gutter)) {
                PrimaryButton(
                    stringResource(if (locate is LocateState.Locating) R.string.locating else R.string.use_my_location),
                    onClick = {
                        if (vm.hasLocationPermission()) vm.useCurrentLocation(fallback) { if (it) onChosen() }
                        else permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                    },
                    icon = Icons.Rounded.MyLocation, modifier = Modifier.fillMaxWidth(), enabled = locate !is LocateState.Locating,
                )
                LocateMessage(locate)
            }
        }
        if (vm.geocoderAvailable) {
            item { SectionHeader(stringResource(R.string.search_city)) }
            item {
                TextField(
                    value = query, onValueChange = { query = it; vm.search(it) }, singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_city_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) },
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter),
                )
            }
            items(results, key = { "${it.latitude},${it.longitude}" }) { p ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.choose(p); onChosen() }.padding(horizontal = Space.gutter, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.LocationOn, null, tint = Rehla.colors.textSecondary)
                    Spacer(Modifier.width(Space.m))
                    Column {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        if (p.detail.isNotBlank()) Text(p.detail, style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary)
                    }
                }
            }
            if (!searching && query.trim().length >= 2 && results.isEmpty()) item {
                Text(stringResource(R.string.no_city_found), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.s))
            }
        } else {
            item {
                Text(stringResource(R.string.city_search_unavailable), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
                    modifier = Modifier.padding(Space.gutter))
            }
        }
        item {
            TextButton(onClick = { manual = !manual }, modifier = Modifier.padding(horizontal = Space.xs, vertical = Space.xs)) {
                Text(stringResource(R.string.enter_coordinates))
            }
        }
        if (manual) item { ManualCoordinates(onSave = { lat, lng, name -> vm.setManual(lat, lng, name); onChosen() }) }
    }
}

@Composable
private fun ManualCoordinates(onSave: (Double, Double, String) -> Unit) {
    var lat by rememberSaveable { mutableStateOf("") }
    var lng by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    val la = lat.replace(',', '.').toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val lo = lng.replace(',', '.').toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
    Column(Modifier.padding(horizontal = Space.gutter)) {
        OutlinedTextField(name, { name = it.take(40) }, label = { Text(stringResource(R.string.place_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Space.xs))
        Row {
            OutlinedTextField(lat, { lat = it }, label = { Text(stringResource(R.string.latitude)) }, singleLine = true,
                isError = lat.isNotBlank() && la == null, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(Modifier.width(Space.xs))
            OutlinedTextField(lng, { lng = it }, label = { Text(stringResource(R.string.longitude)) }, singleLine = true,
                isError = lng.isNotBlank() && lo == null, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        Spacer(Modifier.height(Space.s))
        SecondaryButton(stringResource(R.string.save), { if (la != null && lo != null) onSave(la, lo, name.ifBlank { "%.3f, %.3f".format(java.util.Locale.US, la, lo) }) },
            enabled = la != null && lo != null)
    }
}

@Composable
fun LocationScreen(contentPadding: PaddingValues, onBack: () -> Unit, vm: PrayerViewModel = hiltViewModel()) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(R.string.location), onBack = onBack)
        LocationPicker(vm, onChosen = onBack, contentPadding = contentPadding) {
            Text(stringResource(R.string.location_rationale), style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary,
                modifier = Modifier.padding(start = Space.gutter, end = Space.gutter, bottom = Space.m))
        }
    }
}
