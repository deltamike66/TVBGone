// MainActivity.kt - TV-B-Gone per Android
// Invia in sequenza i codici POWER di TV-B-Gone con l'emettitore IR del telefono.
// Codici: TV-B-Gone WORLDcodes, CC BY-SA 4.0 Mitch Altman, Limor Fried e altri.

package it.tvbgone

import android.content.Context
import android.hardware.ConsumerIrManager
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val TAG = "TVBGone"
const val PAUSA_TRA_CODICI_MS = 205L   // pausa tra un codice e l'altro, come nel firmware originale

const val ZONA_EU = 0
const val ZONA_NA = 1
const val ZONA_TUTTE = 2

// un codice POWER già espanso: durate in microsecondi, ON/OFF alternati, inizia e finisce con ON
class CodiceIr(val nome: String, val freq: Int, val pausaUs: Int, val pattern: IntArray)

class MainActivity : ComponentActivity() {

    private var ir: ConsumerIrManager? = null
    private var portanti: Array<ConsumerIrManager.CarrierFrequencyRange>? = null

    private var worker: Thread? = null
    @Volatile private var fermati = false

    // stato mostrato a schermo (scritto solo dal thread UI)
    private var stato by mutableStateOf("Pronto")
    private var infoIr by mutableStateOf("")
    private var inCorso by mutableStateOf(false)
    private var avanzamento by mutableFloatStateOf(0f)
    private var zona by mutableIntStateOf(ZONA_EU)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ir = getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        if (ir == null || !ir!!.hasIrEmitter()) {
            ir = null
            stato = "Emettitore IR non trovato"
        } else {
            // intervalli di portante supportati dall'hardware (può essere null su alcuni HAL)
            portanti = ir!!.carrierFrequencies
            val p = portanti
            infoIr = if (p == null || p.isEmpty()) "Portanti supportate: sconosciute"
                     else "Portanti supportate: " + p.joinToString(", ") { "${it.minFrequency}-${it.maxFrequency} Hz" }
            Log.i(TAG, infoIr)
        }

        setContent { Schermata() }
    }

    override fun onDestroy() {
        ferma()
        super.onDestroy()
    }

    // legge un file di codici dagli assets (formato generato da converti_codici.py)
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
    private fun frequenzaDaUsare(f: Int): Int {
        if (f <= 0) return 0                        // codici senza portante: non trasmissibili
        val p = portanti
        if (p == null || p.isEmpty()) return f      // range ignoto: si prova comunque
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
        inCorso = true
        avanzamento = 0f
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        worker = Thread {
            var inviati = 0
            var saltati = 0
            var errori = 0
            val totale = codici.size

            for (i in 0 until totale) {
                if (fermati) break
                val c = codici[i]
                runOnUiThread {
                    stato = "${i + 1}/$totale  ${c.nome}  ${c.freq} Hz"
                    avanzamento = (i + 1).toFloat() / totale
                }

                val freq = frequenzaDaUsare(c.freq)
                if (freq == 0) {
                    saltati++
                    Log.i(TAG, "saltato ${c.nome}: portante ${c.freq} Hz non supportata")
                    continue
                }
                if (freq != c.freq) Log.i(TAG, "${c.nome}: portante ${c.freq} Hz inviata a $freq Hz")

                try {
                    ir!!.transmit(freq, c.pattern)   // sincrona: ritorna a trasmissione finita
                    inviati++
                } catch (e: Exception) {
                    errori++
                    Log.e(TAG, "errore su ${c.nome}", e)
                }

                try {
                    Thread.sleep(c.pausaUs / 1000 + PAUSA_TRA_CODICI_MS)
                } catch (e: InterruptedException) {
                    break
                }
            }

            val esito = (if (fermati) "Fermato" else "Finito") +
                        ": inviati $inviati, saltati $saltati, errori $errori"
            Log.i(TAG, esito)
            runOnUiThread {
                stato = esito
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

    @Composable
    private fun Schermata() {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("TV-B-Gone", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(24.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(zona == ZONA_EU, { zona = ZONA_EU }, enabled = !inCorso)
                        Text("EU")
                        RadioButton(zona == ZONA_NA, { zona = ZONA_NA }, enabled = !inCorso)
                        Text("NA")
                        RadioButton(zona == ZONA_TUTTE, { zona = ZONA_TUTTE }, enabled = !inCorso)
                        Text("Tutte")
                    }
                    Spacer(Modifier.height(24.dp))

                    Button(
                        onClick = { if (inCorso) ferma() else avvia() },
                        enabled = ir != null,
                        shape = CircleShape,
                        modifier = Modifier.size(200.dp)
                    ) {
                        Text(if (inCorso) "STOP" else "VIA!", fontSize = 30.sp)
                    }
                    Spacer(Modifier.height(24.dp))

                    LinearProgressIndicator(progress = { avanzamento }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Text(stato)
                    Spacer(Modifier.height(12.dp))
                    Text(infoIr, fontSize = 12.sp)
                }
            }
        }
    }
}
