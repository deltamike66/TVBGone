// MainActivity.kt - TV-B-Gone per Android
// Invia in sequenza i codici POWER di TV-B-Gone con l'emettitore IR del telefono.
// Codici: TV-B-Gone WORLDcodes, CC BY-SA 4.0 Mitch Altman, Limor Fried e altri.
//
// MainActivity.kt - TV-B-Gone for Android
// Sends the TV-B-Gone POWER codes one after another through the phone's IR emitter.
// Codes: TV-B-Gone WORLDcodes, CC BY-SA 4.0 Mitch Altman, Limor Fried and others.

package io.github.deltamike66.tvbgone

import android.content.Context
import android.hardware.ConsumerIrManager
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.Locale

const val TAG = "TVBGone"
const val PAUSA_TRA_CODICI_MS = 205L   // pausa tra un codice e l'altro, come nel firmware originale
                                      // delay between codes, as in the original firmware

const val ZONA_EU = 0
const val ZONA_NA = 1
const val ZONA_TUTTE = 2

// palette: sfondo blu notte, pulsante rosso, accento ciano
// palette: midnight blue background, red button, cyan accent
val ColoreSfondoAlto = Color(0xFF161E3A)
val ColoreSfondoBasso = Color(0xFF05070D)
val ColoreRosso = Color(0xFFFF3B3B)
val ColoreRossoScuro = Color(0xFFA3122A)
val ColoreAccento = Color(0xFF3DDCFF)
val ColoreGiallo = Color(0xFFFFC14D)
val ColoreTestoTenue = Color(0xFF8A93B0)
val ColoreCard = Color(0x14FFFFFF)

// un codice POWER già espanso: durate in microsecondi, ON/OFF alternati, inizia e finisce con ON
// an expanded POWER code: durations in microseconds, alternating ON/OFF, starting and ending with ON
class CodiceIr(val nome: String, val freq: Int, val pausaUs: Int, val pattern: IntArray)

class MainActivity : ComponentActivity() {

    private var ir: ConsumerIrManager? = null
    private var portanti: Array<ConsumerIrManager.CarrierFrequencyRange>? = null

    private var worker: Thread? = null
    @Volatile private var fermati = false

    // stato mostrato a schermo (scritto solo dal thread UI)
    // state shown on screen (written only by the UI thread)
    private var stato by mutableStateOf("")
    private var infoIr by mutableStateOf("")
    private var inCorso by mutableStateOf(false)
    private var avanzamento by mutableFloatStateOf(0f)
    private var zona by mutableIntStateOf(ZONA_EU)
    private var nInviati by mutableIntStateOf(0)
    private var nSaltati by mutableIntStateOf(0)
    private var nErrori by mutableIntStateOf(0)
    private var mostraInfo by mutableStateOf(false)
    private var inPausa by mutableStateOf(false)   // fermato con STOP, si può riprendere / stopped with STOP, can be resumed
    private var prossimo = 0                       // indice del prossimo codice da inviare / index of the next code to send
    private var stealth by mutableStateOf(false)   // casella "modalità invisibile" / "stealth mode" checkbox
    private var schermoNero by mutableStateOf(false)   // schermata nera della modalità invisibile attiva / stealth black screen shown

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // barre di sistema trasparenti con icone chiare, sopra lo sfondo scuro
        // transparent system bars with light icons, over the dark background
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        stato = getString(R.string.stato_pronto)
        stealth = getPreferences(MODE_PRIVATE).getBoolean("stealth", false)
        ir = getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        if (ir == null || !ir!!.hasIrEmitter()) {
            ir = null
            stato = getString(R.string.ir_assente)
        } else {
            // intervalli di portante supportati dall'hardware (può essere null su alcuni HAL)
            // carrier frequency ranges supported by the hardware (may be null on some HALs)
            portanti = ir!!.carrierFrequencies
            val p = portanti
            infoIr = if (p == null || p.isEmpty()) getString(R.string.portanti_sconosciute)
                     else getString(R.string.portanti_supportate, p.joinToString(", ") {
                         // frequenze fisse (min = max) come "38", intervalli come "30-60"
                         // fixed frequencies (min = max) as "38", ranges as "30-60"
                         if (it.minFrequency == it.maxFrequency) khz(it.minFrequency)
                         else khz(it.minFrequency) + "-" + khz(it.maxFrequency)
                     } + " kHz")
            Log.i(TAG, infoIr)
        }

        setContent { Schermata() }
    }

    override fun onDestroy() {
        ferma()
        super.onDestroy()
    }

    private fun khz(hz: Int): String =
        if (hz % 1000 == 0) "${hz / 1000}" else String.format(Locale.getDefault(), "%.1f", hz / 1000.0)

    // legge un file di codici dagli assets (formato generato da converti_codici.py)
    // reads a code file from the assets (format produced by converti_codici.py)
    private fun caricaCodici(file: String): List<CodiceIr> {
        val lista = ArrayList<CodiceIr>()
        assets.open(file).bufferedReader().useLines { righe ->
            for (r in righe) {
                if (r.isBlank() || r.startsWith("#")) continue
                val t = r.trim().split(' ')
                val pattern = IntArray(t.size - 3) { t[it + 3].toInt() }
                lista.add(CodiceIr(t[0], t[1].toInt(), t[2].toInt(), pattern))
            }
        }
        return lista
    }

    // costruisce la lista da inviare; con "tutte" prima EU poi NA, senza ripetere i codici in comune
    // builds the list to send; with "all", EU first then NA, without repeating shared codes
    private fun listaPerZona(z: Int): List<CodiceIr> {
        if (z == ZONA_EU) return caricaCodici("codici_eu.txt")
        if (z == ZONA_NA) return caricaCodici("codici_na.txt")
        val lista = ArrayList(caricaCodici("codici_eu.txt"))
        val giaPresenti = HashSet<String>()
        for (c in lista) giaPresenti.add(c.nome)
        for (c in caricaCodici("codici_na.txt")) {
            if (!giaPresenti.contains(c.nome)) lista.add(c)
        }
        return lista
    }

    // portante da usare per f: f stessa se supportata, altrimenti la supportata più vicina
    // (entro il 10%, i ricevitori IR tollerano lo scarto); 0 se il codice va saltato.
    // Molti HAL (es. Xiaomi) dichiarano solo poche frequenze fisse tipo 38000-38000.
    // Carrier to use for f: f itself if supported, otherwise the closest supported one
    // (within 10%, IR receivers tolerate the difference); 0 if the code must be skipped.
    // Many HALs (e.g. Xiaomi) declare only a few fixed frequencies such as 38000-38000.
    private fun frequenzaDaUsare(f: Int): Int {
        if (f <= 0) return 0                        // codici senza portante: non trasmissibili / codes without carrier: can't be sent
        val p = portanti
        if (p == null || p.isEmpty()) return f      // range ignoto: si prova comunque / unknown range: try anyway
        var migliore = 0
        var scartoMin = Int.MAX_VALUE
        for (r in p) {
            if (f >= r.minFrequency && f <= r.maxFrequency) return f
            val vicina = if (f < r.minFrequency) r.minFrequency else r.maxFrequency
            val scarto = Math.abs(f - vicina)
            if (scarto < scartoMin) {
                scartoMin = scarto
                migliore = vicina
            }
        }
        return if (scartoMin <= f / 10) migliore else 0
    }

    private fun avvia() {
        if (inCorso || ir == null) return
        val codici = listaPerZona(zona)
        fermati = false
        if (!inPausa) azzera()
        // si riparte da dove ci si era fermati (0 se è un nuovo giro)
        // resume from where we stopped (0 for a new round)
        val inizio = prossimo
        val giaInviati = nInviati
        val giaSaltati = nSaltati
        val giaErrori = nErrori
        inPausa = false
        inCorso = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        worker = Thread {
            var inviati = giaInviati
            var saltati = giaSaltati
            var errori = giaErrori
            val totale = codici.size
            var daInviare = inizio

            fun aggiornaConteggi() {
                val a = inviati; val b = saltati; val e = errori
                runOnUiThread { nInviati = a; nSaltati = b; nErrori = e }
            }

            for (i in inizio until totale) {
                if (fermati) break
                val c = codici[i]
                runOnUiThread {
                    stato = getString(R.string.stato_invio, i + 1, totale, c.nome, c.freq / 1000.0)
                    avanzamento = (i + 1).toFloat() / totale
                }

                val freq = frequenzaDaUsare(c.freq)
                if (freq == 0) {
                    saltati++
                    Log.i(TAG, "saltato ${c.nome}: portante ${c.freq} Hz non supportata")
                    aggiornaConteggi()
                    daInviare = i + 1
                    continue
                }
                if (freq != c.freq) Log.i(TAG, "${c.nome}: portante ${c.freq} Hz inviata a $freq Hz")

                try {
                    ir!!.transmit(freq, c.pattern)   // sincrona: ritorna a trasmissione finita / synchronous: returns when done
                    inviati++
                } catch (e: Exception) {
                    errori++
                    Log.e(TAG, "errore su ${c.nome}", e)
                }
                aggiornaConteggi()
                daInviare = i + 1

                try {
                    Thread.sleep(c.pausaUs / 1000 + PAUSA_TRA_CODICI_MS)
                } catch (e: InterruptedException) {
                    break
                }
            }

            val pausa = fermati && daInviare < totale
            val esito = if (pausa) getString(R.string.stato_pausa, daInviare, totale)
                        else getString(R.string.stato_finito)
            Log.i(TAG, "$esito (inviati $inviati, saltati $saltati, errori $errori)")
            runOnUiThread {
                stato = esito
                inPausa = pausa
                prossimo = if (pausa) daInviare else 0
                inCorso = false
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        worker!!.start()
    }

    private fun ferma() {
        fermati = true
        worker?.interrupt()
    }

    // modalità invisibile: schermo nero, barre di sistema nascoste e luminosità al minimo
    // stealth mode: black screen, hidden system bars and minimum brightness
    private fun entraStealth() {
        schermoNero = true
        val barre = WindowCompat.getInsetsController(window, window.decorView)
        barre.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        barre.hide(WindowInsetsCompat.Type.systemBars())
        window.attributes = window.attributes.apply { screenBrightness = 0.01f }
    }

    private fun esciStealth() {
        schermoNero = false
        WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }

    private fun cambiaStealth(attivo: Boolean) {
        stealth = attivo
        getPreferences(MODE_PRIVATE).edit { putBoolean("stealth", attivo) }
    }

    // torna allo stato iniziale: il prossimo VIA! riparte dal primo codice
    // back to the initial state: the next GO! starts again from the first code
    private fun azzera() {
        if (inCorso) return
        inPausa = false
        prossimo = 0
        avanzamento = 0f
        nInviati = 0
        nSaltati = 0
        nErrori = 0
        stato = getString(R.string.stato_pronto)
    }

    @Composable
    private fun Schermata() {
        MaterialTheme(colorScheme = darkColorScheme(primary = ColoreAccento)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(ColoreSfondoAlto, ColoreSfondoBasso)))
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween   // lo spazio avanzato va tra gli elementi / leftover space goes between items
                ) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "TV-B-GONE",
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 6.sp,
                        color = Color.White
                    )
                    // l'illustrazione prende quasi tutto lo spazio libero (max 170 dp) e si
                    // rimpicciolisce se lo schermo è basso, così sotto non si taglia niente
                    // the illustration takes almost all the free space (max 170 dp) and
                    // shrinks on short screens, so nothing below gets cut off
                    Image(
                        painter = painterResource(R.drawable.illustrazione),
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp).weight(8f, fill = false)
                    )

                    Spacer(Modifier.weight(1f))
                    PulsanteIr()
                    PulsanteRicomincia()
                    Spacer(Modifier.weight(1f))

                    SelettoreZona()
                    CasellaStealth()
                    PannelloStato()
                    Spacer(Modifier.height(12.dp))
                    Text(infoIr, fontSize = 11.sp, color = ColoreTestoTenue, textAlign = TextAlign.Center)
                }

                // pulsante informazioni in alto a destra
                // info button in the top right corner
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .safeDrawingPadding()
                        .padding(12.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ColoreCard)
                        .clickable { mostraInfo = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text("i", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                if (mostraInfo) FinestraInfo { mostraInfo = false }
                if (schermoNero) SchermoNero()
            }
        }
    }

    // grande pulsante rotondo con anello di avanzamento e onde IR animate durante l'invio
    // big round button with progress ring and animated IR waves while sending
    @Composable
    private fun PulsanteIr() {
        val vibrazione = LocalHapticFeedback.current
        val onde = rememberInfiniteTransition(label = "onde")
        val fase by onde.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
            label = "fase"
        )
        val progresso by animateFloatAsState(avanzamento, label = "progresso")
        val colore by animateColorAsState(
            when {
                ir == null -> Color(0xFF3A3F55)
                inCorso -> ColoreRossoScuro
                else -> ColoreRosso
            },
            label = "colore"
        )

        Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val raggioPulsante = 90.dp.toPx()
                if (inCorso) {
                    // tre onde sfasate che si allargano e svaniscono
                    // three staggered waves that expand and fade out
                    for (k in 0 until 3) {
                        val t = (fase + k / 3f) % 1f
                        drawCircle(
                            color = ColoreRosso.copy(alpha = (1f - t) * 0.45f),
                            radius = raggioPulsante + t * (size.minDimension / 2 - raggioPulsante),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }
                val raggioAnello = raggioPulsante + 16.dp.toPx()
                val angolo = Offset(center.x - raggioAnello, center.y - raggioAnello)
                val lato = Size(raggioAnello * 2, raggioAnello * 2)
                val spessore = 6.dp.toPx()
                drawArc(Color.White.copy(alpha = 0.08f), 0f, 360f, false, angolo, lato, style = Stroke(spessore))
                drawArc(
                    ColoreAccento, -90f, 360f * progresso, false, angolo, lato,
                    style = Stroke(spessore, cap = StrokeCap.Round)
                )
            }

            Box(
                modifier = Modifier
                    .size(180.dp)
                    .shadow(28.dp, CircleShape, ambientColor = colore, spotColor = colore)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(lerp(colore, Color.White, 0.3f), colore)))
                    .clickable(enabled = ir != null) {
                        vibrazione.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (inCorso) ferma()
                        else {
                            if (stealth) entraStealth()
                            avvia()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(
                            if (inCorso) R.string.pulsante_stop
                            else if (inPausa) R.string.pulsante_riprendi
                            else R.string.pulsante_via
                        ),
                        fontSize = if (inPausa && !inCorso) 28.sp else 42.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    if (inCorso || inPausa) {
                        Text("${(avanzamento * 100).toInt()}%", fontSize = 16.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }

    // finestra con crediti, licenza dei codici e link al sito di TV-B-Gone
    // dialog with credits, code license and links to the TV-B-Gone website
    @Composable
    private fun FinestraInfo(chiudi: () -> Unit) {
        val apriLink = LocalUriHandler.current
        val versione = packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        Dialog(onDismissRequest = chiudi) {
            Column(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(ColoreSfondoAlto)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Text(stringResource(R.string.info_titolo), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.info_inventore), fontSize = 14.sp, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.info_codici), fontSize = 14.sp, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.info_non_ufficiale), fontSize = 13.sp, color = ColoreTestoTenue)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.info_uso_responsabile), fontSize = 13.sp, color = ColoreTestoTenue)
                Spacer(Modifier.height(20.dp))

                // invito a scoprire i kit originali
                // invitation to discover the original kits
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(ColoreRosso)
                        .clickable { apriLink.openUri("https://www.tvbgone.com/") }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.info_sito), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .clickable { apriLink.openUri("https://www.cornfieldelectronics.com/") }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.info_cornfield), fontSize = 14.sp, color = ColoreAccento)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .clickable { apriLink.openUri("https://creativecommons.org/licenses/by-sa/4.0/") }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.info_licenza), fontSize = 14.sp, color = ColoreAccento)
                }

                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.info_versione, versione),
                        fontSize = 12.sp,
                        color = ColoreTestoTenue,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        stringResource(R.string.info_chiudi),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ColoreAccento,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { chiudi() }.padding(12.dp)
                    )
                }
            }
        }
    }

    // pulsante per ripartire da capo, visibile solo da fermi dopo aver inviato qualcosa
    // button to start over, visible only when stopped after sending something
    @Composable
    private fun PulsanteRicomincia() {
        val visibile = !inCorso && avanzamento > 0f
        val opacita by animateFloatAsState(if (visibile) 1f else 0f, label = "ricomincia")
        Box(
            modifier = Modifier
                .alpha(opacita)
                .clip(RoundedCornerShape(50))
                .background(ColoreCard)
                .clickable(enabled = visibile) { azzera() }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.ricomincia), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White)
        }
    }

    // selettore della zona a pillola, con la voce scelta evidenziata
    // pill-shaped region selector, with the chosen item highlighted
    @Composable
    private fun SelettoreZona() {
        val voci = listOf(ZONA_EU to R.string.zona_eu, ZONA_NA to R.string.zona_na, ZONA_TUTTE to R.string.zona_tutte)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(ColoreCard)
                .padding(4.dp)
        ) {
            for ((valore, etichetta) in voci) {
                val scelta = zona == valore
                val sfondo by animateColorAsState(if (scelta) ColoreAccento else Color.Transparent, label = "zona")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(sfondo)
                        .clickable(enabled = !inCorso) {
                            if (zona != valore) {
                                zona = valore
                                azzera()   // cambiando zona si riparte dall'inizio / changing region restarts from the beginning
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(etichetta),
                        fontSize = 14.sp,
                        fontWeight = if (scelta) FontWeight.Bold else FontWeight.Medium,
                        color = if (scelta) ColoreSfondoBasso
                                else if (inCorso) ColoreTestoTenue else Color.White
                    )
                }
            }
        }
    }

    // casella per attivare la modalità invisibile
    // checkbox to turn on stealth mode
    @Composable
    private fun CasellaStealth() {
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .clickable(enabled = !inCorso) { cambiaStealth(!stealth) }
                .padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = stealth,
                onCheckedChange = null,   // gestito dalla riga intera / handled by the whole row
                enabled = !inCorso,
                colors = CheckboxDefaults.colors(checkedColor = ColoreAccento, uncheckedColor = ColoreTestoTenue),
                modifier = Modifier.padding(12.dp)
            )
            Text(stringResource(R.string.stealth), fontSize = 14.sp, color = if (inCorso) ColoreTestoTenue else Color.White)
        }
    }

    // schermata nera della modalità invisibile: durante l'invio un tocco mette in pausa,
    // in pausa si sceglie se continuare o fermarsi, a fine giro un tocco torna all'app
    // stealth black screen: while sending a tap pauses, when paused you choose whether
    // to continue or stop, at the end of the round a tap goes back to the app
    @Composable
    private fun SchermoNero() {
        val coloreScritte = Color(0xFF9E9E9E)
        BackHandler { if (inCorso) ferma() else esciStealth() }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures {
                        if (inCorso) ferma()
                        else if (!inPausa) esciStealth()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (!inCorso && inPausa) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.stealth_pausa), fontSize = 10.sp, color = coloreScritte)
                    Row {
                        Text(
                            stringResource(R.string.stealth_continua),
                            fontSize = 10.sp,
                            color = coloreScritte,
                            modifier = Modifier.clickable { avvia() }.padding(16.dp)
                        )
                        Text(
                            stringResource(R.string.stealth_stop),
                            fontSize = 10.sp,
                            color = coloreScritte,
                            modifier = Modifier.clickable { esciStealth() }.padding(16.dp)
                        )
                    }
                }
            } else if (!inCorso) {
                Text(stringResource(R.string.stealth_ok), fontSize = 10.sp, color = coloreScritte)
            }
        }
    }

    // riquadro con il codice in corso e i contatori
    // panel with the current code and the counters
    @Composable
    private fun PannelloStato() {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ColoreCard)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                stato,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                Contatore(stringResource(R.string.inviati), nInviati, ColoreAccento, Modifier.weight(1f))
                Contatore(stringResource(R.string.saltati), nSaltati, ColoreGiallo, Modifier.weight(1f))
                Contatore(stringResource(R.string.errori), nErrori, ColoreRosso, Modifier.weight(1f))
            }
        }
    }

    @Composable
    private fun Contatore(etichetta: String, valore: Int, colore: Color, modifier: Modifier) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$valore", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = colore)
            Text(etichetta, fontSize = 12.sp, color = ColoreTestoTenue)
        }
    }
}
