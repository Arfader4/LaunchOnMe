package pl.rafal.pickonme

import android.Manifest
import android.app.Activity
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            PickOnMeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    EkranCzyszczeniaGalerii()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EkranCzyszczeniaGalerii() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repozytorium = remember { ZdjecieRepozytorium(context) }
    val bazaDanych = remember { AppDatabase.getDatabase(context) }
    val postepDao = remember { bazaDanych.postepDao() }

    var czyMaUprawnienia by remember { mutableStateOf(false) }
    var wszystkieZdjeciaZUrządzenia by remember { mutableStateOf<List<ZdjecieItem>>(emptyList()) }
    val przejrzaneIdsLista by postepDao.obserwujPrzejrzaneIds().collectAsState(initial = emptyList())
    val przejrzaneIdsSet = remember(przejrzaneIdsLista) { przejrzaneIdsLista.toSet() }

    var wybranyFolder by remember { mutableStateOf("Wszystkie") }
    var menuFolderowRozwiniete by remember { mutableStateOf(false) }
    var pokazPodgladKosza by remember { mutableStateOf(false) }

    val doUsuniecia = remember { mutableStateListOf<ZdjecieItem>() }
    val doUsunieciaIdsSet = remember(doUsuniecia.size) { doUsuniecia.map { it.id }.toSet() }
    val historiaSesji = remember { mutableStateListOf<Pair<ZdjecieItem, Boolean>>() }

    val nieprzejrzaneZdjecia = remember(wszystkieZdjeciaZUrządzenia, przejrzaneIdsSet, doUsunieciaIdsSet) {
        wszystkieZdjeciaZUrządzenia.filter { it.id !in przejrzaneIdsSet && it.id !in doUsunieciaIdsSet }
    }

    val dostepneFoldery = remember(nieprzejrzaneZdjecia) {
        val pogrupowane = nieprzejrzaneZdjecia.groupBy { it.folder }
        listOf("Wszystkie" to nieprzejrzaneZdjecia.size) +
                pogrupowane.map { it.key to it.value.size }.sortedByDescending { it.second }
    }

    val aktywnaKolejka = remember(nieprzejrzaneZdjecia, wybranyFolder) {
        if (wybranyFolder == "Wszystkie") nieprzejrzaneZdjecia
        else nieprzejrzaneZdjecia.filter { it.folder == wybranyFolder }
    }

    val calkowitaLiczbaWFolderze = remember(wszystkieZdjeciaZUrządzenia, wybranyFolder) {
        if (wybranyFolder == "Wszystkie") wszystkieZdjeciaZUrządzenia.size
        else wszystkieZdjeciaZUrządzenia.count { it.folder == wybranyFolder }
    }
    val postepProcentowy by animateFloatAsState(
        targetValue = if (calkowitaLiczbaWFolderze > 0) {
            1f - (aktywnaKolejka.size.toFloat() / calkowitaLiczbaWFolderze.toFloat())
        } else 1f,
        animationSpec = tween(300),
        label = "postep"
    )

    val sumaBajtowDoUsuniecia = remember(doUsuniecia.size) {
        doUsuniecia.sumOf { it.rozmiarBajty }
    }

    val trashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val rozmiarTekst = formatujRozmiar(sumaBajtowDoUsuniecia)
            Toast.makeText(context, "Przeniesiono do kosza (${doUsuniecia.size} szt. / $rozmiarTekst)", Toast.LENGTH_LONG).show()

            val usunieteIds = doUsuniecia.map { it.id }.toSet()
            wszystkieZdjeciaZUrządzenia = wszystkieZdjeciaZUrządzenia.filterNot { it.id in usunieteIds }
            doUsuniecia.clear()
            historiaSesji.clear()
            pokazPodgladKosza = false
        }
    }

    val uprawnieniaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { wyniki ->
        czyMaUprawnienia = wyniki.values.any { it }
    }

    LaunchedEffect(Unit) {
        val wymagane = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        uprawnieniaLauncher.launch(wymagane)
    }

    LaunchedEffect(czyMaUprawnienia) {
        if (czyMaUprawnienia) {
            wszystkieZdjeciaZUrządzenia = repozytorium.pobierzWszystkieZdjecia()
        }
    }

    fun uruchomKoszSystemowy() {
        if (doUsuniecia.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uris = doUsuniecia.map { it.uri }
            val pendingIntent = MediaStore.createTrashRequest(context.contentResolver, uris, true)
            val request = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
            trashLauncher.launch(request)
        } else {
            Toast.makeText(context, "Kosz systemowy wymaga Androida 11+", Toast.LENGTH_LONG).show()
        }
    }

    if (!czyMaUprawnienia) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(48.dp), tint = AccentPrimary)
                Spacer(Modifier.height(12.dp))
                Text("Nadaj dostęp do galerii, aby rozpocząć.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Surface(
                            onClick = { menuFolderowRozwiniete = true },
                            shape = CircleShape,
                            color = DarkSurfaceVariant,
                            border = BorderStroke(1.dp, DarkOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = AccentPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = wybranyFolder,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = DarkBackground
                                ) {
                                    Text(
                                        text = "${aktywnaKolejka.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuFolderowRozwiniete,
                            onDismissRequest = { menuFolderowRozwiniete = false },
                            modifier = Modifier.background(DarkSurface)
                        ) {
                            dostepneFoldery.forEach { (nazwaFolderu, licznik) ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(nazwaFolderu, fontWeight = if (nazwaFolderu == wybranyFolder) FontWeight.Bold else FontWeight.Normal)
                                            Spacer(Modifier.width(16.dp))
                                            Text("$licznik", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    },
                                    onClick = {
                                        wybranyFolder = nazwaFolderu
                                        menuFolderowRozwiniete = false
                                    }
                                )
                            }
                            HorizontalDivider(color = DarkOutline)
                            DropdownMenuItem(
                                text = { Text("Resetuj historię", color = AccentDelete) },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = AccentDelete) },
                                onClick = {
                                    menuFolderowRozwiniete = false
                                    scope.launch {
                                        postepDao.wyczyscCalaHistorie()
                                        Toast.makeText(context, "Historia przejrzanych wyczyszczona", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }

                    Surface(
                        onClick = { if (doUsuniecia.isNotEmpty()) pokazPodgladKosza = true },
                        shape = CircleShape,
                        color = if (doUsuniecia.isNotEmpty()) AccentDelete.copy(alpha = 0.16f) else DarkSurfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (doUsuniecia.isNotEmpty()) AccentDelete.copy(alpha = 0.5f) else DarkOutline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (doUsuniecia.isNotEmpty()) AccentDelete else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (doUsuniecia.isNotEmpty()) "${doUsuniecia.size} • ${formatujRozmiar(sumaBajtowDoUsuniecia)}" else "Kosz pusty",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (doUsuniecia.isNotEmpty()) AccentDelete else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { postepProcentowy },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = AccentPrimary,
                    trackColor = DarkSurfaceVariant
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val pierwszaKarta = aktywnaKolejka.getOrNull(0)
                val drugaKarta = aktywnaKolejka.getOrNull(1)

                if (pierwszaKarta != null) {
                    if (drugaKarta != null) {
                        key(drugaKarta.id) {
                            KartaTla(zdjecie = drugaKarta)
                        }
                    }

                    key(pierwszaKarta.id) {
                        KartaZdjecia(
                            zdjecie = pierwszaKarta,
                            onPrzesunietoWLewo = {
                                doUsuniecia.add(pierwszaKarta)
                                historiaSesji.add(pierwszaKarta to true)
                            },
                            onPrzesunietoWPrawo = {
                                historiaSesji.add(pierwszaKarta to false)
                                scope.launch {
                                    postepDao.oznaczJakoPrzejrzane(PrzejrzaneZdjecieEntity(pierwszaKarta.id))
                                }
                            }
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = DarkSurface,
                        border = BorderStroke(1.dp, DarkOutline),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = AccentKeep.copy(alpha = 0.15f),
                                modifier = Modifier.size(72.dp)
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.padding(18.dp),
                                    tint = AccentKeep
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Folder wyczyszczony!",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Brak kolejnych nieprzejrzanych zdjęć w tym widoku.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (doUsuniecia.isNotEmpty()) {
                                Spacer(Modifier.height(20.dp))
                                Button(
                                    onClick = { pokazPodgladKosza = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentDelete),
                                    shape = CircleShape
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Opróżnij kolejkę (${formatujRozmiar(sumaBajtowDoUsuniecia)})")
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        aktywnaKolejka.firstOrNull()?.let { zdjecie ->
                            doUsuniecia.add(zdjecie)
                            historiaSesji.add(zdjecie to true)
                        }
                    },
                    enabled = aktywnaKolejka.isNotEmpty(),
                    shape = CircleShape,
                    color = AccentDelete.copy(alpha = if (aktywnaKolejka.isNotEmpty()) 0.15f else 0.05f),
                    border = BorderStroke(1.5.dp, AccentDelete.copy(alpha = if (aktywnaKolejka.isNotEmpty()) 0.6f else 0.2f)),
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Do kosza",
                            tint = AccentDelete.copy(alpha = if (aktywnaKolejka.isNotEmpty()) 1f else 0.3f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Surface(
                    onClick = {
                        if (historiaSesji.isNotEmpty()) {
                            val (ostatnieZdjecie, czyByloDoUsuniecia) = historiaSesji.removeAt(historiaSesji.lastIndex)
                            if (czyByloDoUsuniecia) {
                                doUsuniecia.removeAll { it.id == ostatnieZdjecie.id }
                            } else {
                                scope.launch {
                                    postepDao.usunZPrzejrzanych(ostatnieZdjecie.id)
                                }
                            }
                        }
                    },
                    enabled = historiaSesji.isNotEmpty(),
                    shape = CircleShape,
                    color = DarkSurfaceVariant,
                    border = BorderStroke(1.dp, DarkOutline),
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Cofnij",
                            tint = if (historiaSesji.isNotEmpty()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    onClick = {
                        aktywnaKolejka.firstOrNull()?.let { zdjecie ->
                            historiaSesji.add(zdjecie to false)
                            scope.launch {
                                postepDao.oznaczJakoPrzejrzane(PrzejrzaneZdjecieEntity(zdjecie.id))
                            }
                        }
                    },
                    enabled = aktywnaKolejka.isNotEmpty(),
                    shape = CircleShape,
                    color = AccentKeep.copy(alpha = if (aktywnaKolejka.isNotEmpty()) 0.15f else 0.05f),
                    border = BorderStroke(1.5.dp, AccentKeep.copy(alpha = if (aktywnaKolejka.isNotEmpty()) 0.6f else 0.2f)),
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Zostaw",
                            tint = AccentKeep.copy(alpha = if (aktywnaKolejka.isNotEmpty()) 1f else 0.3f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }

    if (pokazPodgladKosza) {
        ModalBottomSheet(
            onDismissRequest = { pokazPodgladKosza = false },
            containerColor = DarkSurface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = DarkOutline) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Do usunięcia (${doUsuniecia.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Zwolnisz ${formatujRozmiar(sumaBajtowDoUsuniecia)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AccentKeep,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = { uruchomKoszSystemowy() },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentDelete),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Przenieś do kosza")
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Dotknij miniatury, aby przywrócić zdjęcie z kolejki:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 420.dp)
                ) {
                    items(doUsuniecia, key = { it.id }) { zdjecie ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, DarkOutline, RoundedCornerShape(12.dp))
                                .clickable {
                                    doUsuniecia.remove(zdjecie)
                                    historiaSesji.removeAll { it.first.id == zdjecie.id }
                                    if (doUsuniecia.isEmpty()) pokazPodgladKosza = false
                                }
                        ) {
                            AsyncImage(
                                model = zdjecie.uri,
                                contentDescription = zdjecie.nazwa,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                shape = CircleShape,
                                color = DarkBackground.copy(alpha = 0.75f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(26.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Przywróć",
                                    tint = Color.White,
                                    modifier = Modifier.padding(5.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                        )
                                    )
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = formatujRozmiar(zdjecie.rozmiarBajty),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KartaTla(zdjecie: ZdjecieItem) {
    Card(
        modifier = Modifier
            .fillMaxSize()
            .scale(0.94f)
            .alpha(0.45f),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, DarkOutline)
    ) {
        AsyncImage(
            model = zdjecie.uri,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
fun KartaZdjecia(
    zdjecie: ZdjecieItem,
    onPrzesunietoWLewo: () -> Unit,
    onPrzesunietoWPrawo: () -> Unit
) {
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val progPrzesuniecia = 260f

    val postepGestu = (abs(offsetX.value) / progPrzesuniecia).coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .graphicsLayer {
                rotationZ = offsetX.value / 38f
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        scope.launch {
                            when {
                                offsetX.value < -progPrzesuniecia -> {
                                    offsetX.animateTo(-1300f, tween(180))
                                    onPrzesunietoWLewo()
                                }
                                offsetX.value > progPrzesuniecia -> {
                                    offsetX.animateTo(1300f, tween(180))
                                    onPrzesunietoWPrawo()
                                }
                                else -> {
                                    offsetX.animateTo(0f, tween(180))
                                }
                            }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            offsetX.snapTo(offsetX.value + dragAmount.x)
                        }
                    }
                )
            },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                offsetX.value < -30f -> AccentDelete.copy(alpha = postepGestu)
                offsetX.value > 30f -> AccentKeep.copy(alpha = postepGestu)
                else -> DarkOutline
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = zdjecie.uri,
                contentDescription = zdjecie.nazwa,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )

            if (offsetX.value != 0f) {
                val kolorPoswiaty = if (offsetX.value < 0f) AccentDelete else AccentKeep
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(kolorPoswiaty.copy(alpha = postepGestu * 0.22f))
                )
            }

            if (offsetX.value > 20f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(24.dp)
                        .rotate(-12f)
                        .alpha(postepGestu)
                        .background(DarkBackground.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                        .border(2.5.dp, AccentKeep, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "ZOSTAW",
                        color = AccentKeep,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp,
                        letterSpacing = 2.sp
                    )
                }
            }

            if (offsetX.value < -20f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(24.dp)
                        .rotate(12f)
                        .alpha(postepGestu)
                        .background(DarkBackground.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                        .border(2.5.dp, AccentDelete, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "USUŃ",
                        color = AccentDelete,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp,
                        letterSpacing = 2.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f),
                                Color.Black.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .padding(start = 18.dp, end = 18.dp, top = 36.dp, bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = zdjecie.nazwa,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = zdjecie.folder,
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        shape = CircleShape,
                        color = DarkSurfaceVariant.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, DarkOutline)
                    ) {
                        Text(
                            text = formatujRozmiar(zdjecie.rozmiarBajty),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}
