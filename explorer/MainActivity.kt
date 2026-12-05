// ============================================================================
//  Lushi Explorer 0.2 — LushiPratique, Lubumbashi
//  Centre de gestion numérique natif (Kotlin + Jetpack Compose),
//  inspiré de l'Explorateur Windows, aux couleurs Lushi.
//
//  Architecture (un seul fichier, en couches) :
//    1. Thème et modèle ........ couleurs Lushi, données
//    2. Services ............... Stockage (disques, corbeille), Miniatures,
//                                Securite (analyse, quarantaine, empreinte),
//                                Crypto (Keystore Android), Coffre, Prive,
//                                Archives (ZIP), GitHub, ServeurWifi, Bilan
//    3. Logique ................ ExplorerVM (onglets, presse-papiers,
//                                tâches, annuler, écrans)
//    4. Interface .............. Explorateur, lecteurs, éditeur, coffre,
//                                dossier privé, GitHub, Wi-Fi, tableau de
//                                bord, atelier, réglages, verrou
//    5. Outils ................. tailles, dates, ouverture, partage
// ============================================================================
@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.lushipratique.explorer

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.LruCache
import android.util.Size
import android.webkit.MimeTypeMap
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import kotlin.concurrent.thread

// ============================================================================
// 1. THÈME LUSHI ET MODÈLE
// ============================================================================
val LushiNuit = Color(0xFF0B3B46)
val LushiBleu = Color(0xFF0E7490)
val LushiAmbre = Color(0xFFF59E0B)
val LushiFond = Color(0xFFF1F5F9)
val LushiGris = Color(0xFF64748B)
val LushiRouge = Color(0xFFDC2626)
val LushiVert = Color(0xFF16A34A)

@Composable
fun LushiTheme(theme: String, content: @Composable () -> Unit) {
    val sombre = when (theme) { "sombre" -> true; "clair" -> false; else -> isSystemInDarkTheme() }
    val couleurs = if (sombre) darkColorScheme(
        primary = Color(0xFF22D3EE), onPrimary = Color(0xFF00222A),
        secondary = LushiAmbre, onSecondary = Color(0xFF1F1300),
        background = Color(0xFF0B1418), surface = Color(0xFF111C21),
        surfaceVariant = Color(0xFF1B2A30), onSurface = Color(0xFFE2E8F0),
        onSurfaceVariant = Color(0xFF94A3B8), error = Color(0xFFF87171)
    ) else lightColorScheme(
        primary = LushiBleu, onPrimary = Color.White,
        secondary = LushiAmbre, onSecondary = Color(0xFF1F1300),
        background = LushiFond, surface = Color.White,
        surfaceVariant = Color(0xFFE2E8F0), onSurface = Color(0xFF0F172A),
        onSurfaceVariant = LushiGris, error = LushiRouge
    )
    MaterialTheme(colorScheme = couleurs, content = content)
}

data class Element(val fichier: File, val nom: String, val dossier: Boolean, val taille: Long, val modifie: Long, val nbEnfants: Int) {
    val chemin: String get() = fichier.absolutePath
    val ext: String get() = if (dossier) "" else nom.substringAfterLast('.', "").lowercase(Locale.ROOT)
}

enum class Vue(val libelle: String, val icone: String) { GRILLE("Grandes icônes", "▦"), LISTE("Liste", "☰"), DETAILS("Détails", "≣") }
enum class Tri(val libelle: String) { NOM("Nom"), DATE("Date de modification"), TAILLE("Taille"), TYPE("Type") }
enum class Ecran(val titre: String, val icone: String) {
    EXPLORER("Explorateur", "📁"), ACCUEIL("Tableau de bord", "🏠"), COFFRE("Coffre à clés", "🔐"), PRIVE("Dossier privé", "🔒"),
    QUARANTAINE("Quarantaine", "☣️"), GITHUB("GitHub", "🐙"), WIFI("Partage Wi-Fi", "📶"), ATELIER("Atelier développeur", "🛠️"), REGLAGES("Réglages", "⚙️")
}

enum class Categorie(val libelle: String, val couleur: Color, val icone: String, val exts: Set<String>) {
    DOCUMENT("Document", Color(0xFF2563EB), "📄", setOf("pdf", "doc", "docx", "odt", "rtf", "txt", "md", "epub")),
    TABLEUR("Tableur", Color(0xFF16A34A), "📊", setOf("xls", "xlsx", "xlsm", "ods", "csv", "tsv")),
    PRESENTATION("Présentation", Color(0xFFEA580C), "📽️", setOf("ppt", "pptx", "odp", "key")),
    CODE("Code", Color(0xFF7C3AED), "💻", setOf("html", "htm", "js", "mjs", "ts", "css", "json", "xml", "svg", "py", "java", "kt", "kts", "c", "cpp", "h", "cs", "php", "sql", "sh", "bat", "yml", "yaml", "ini", "log", "dart", "go", "rs", "rb", "vue", "jsx", "tsx", "gradle", "properties", "toml")),
    IMAGE("Image", Color(0xFFDB2777), "🖼️", setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "ico", "avif")),
    AUDIO("Audio", Color(0xFF9333EA), "🎵", setOf("mp3", "wav", "ogg", "m4a", "aac", "opus", "amr", "flac")),
    VIDEO("Vidéo", Color(0xFFDC2626), "🎬", setOf("mp4", "3gp", "mkv", "webm", "avi", "mov")),
    APPLI("Application", Color(0xFF0D9488), "📦", setOf("apk", "aab", "xapk", "apks")),
    ARCHIVE("Archive", Color(0xFFA16207), "🗜️", setOf("zip", "rar", "7z", "tar", "gz")),
    AUTRE("Fichier", Color(0xFF475569), "📃", emptySet());

    companion object { fun de(ext: String): Categorie = values().firstOrNull { ext in it.exts } ?: AUTRE }
}

val EXT_TEXTE = setOf("txt", "md", "csv", "tsv", "log", "ini", "toml", "properties") + Categorie.CODE.exts

class Onglet(var dossier: File) { val precedents = ArrayDeque<File>(); val suivants = ArrayDeque<File>() }
data class Volume(val nom: String, val icone: String, val racine: File)
data class PressePapiers(val fichiers: List<File>, val couper: Boolean)
data class Conflit(val pp: PressePapiers, val noms: List<String>)
data class Tache(val titre: String, val progression: Float, val detail: String)
data class Raccourci(val icone: String, val nom: String, val dossier: File)
data class Verdict(val niveau: Int, val raisons: List<String>)
data class Cle(val id: String, val nom: String, val type: String, val valeur: String, val note: String)
data class Depot(val id: String, val nom: String, val proprio: String, val repo: String, val branche: String, val cleId: String)
data class ElementGh(val nom: String, val chemin: String, val dossier: Boolean, val taille: Long)
data class Execution(val nom: String, val etat: String, val conclusion: String, val date: String, val url: String)
data class ElementPrive(val id: String, val nom: String, val taille: Long, val date: Long)
data class ElementQuarantaine(val stockage: String, val nom: String, val origine: String, val raison: String, val date: Long)
data class Bilan(val categories: Map<Categorie, Long>, val gros: List<Element>, val doublons: List<List<Element>>, val recents: List<Element>, val nb: Int, val total: Long)

sealed class Action(val libelle: String) {
    class Renommer(val paires: List<Pair<File, File>>) : Action("Renommer")
    class Deplacer(val paires: List<Pair<File, File>>) : Action("Déplacer")
    class Corbeille(val paires: List<Pair<File, File>>) : Action("Supprimer")
    class Creer(val fichier: File) : Action("Créer")
}

// ============================================================================
// 2. SERVICES
// ============================================================================

// --- Stockage : disques, listes, corbeille Lushi ---
object Stockage {
    val racine: File get() = Environment.getExternalStorageDirectory()
    val corbeille: File get() = File(racine, ".LushiCorbeille")
    private val index: File get() = File(corbeille, ".index.json")

    fun aAcces(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    fun volumes(ctx: Context): List<Volume> {
        val l = mutableListOf(Volume("Stockage interne", "📱", racine))
        ctx.getExternalFilesDirs(null).filterNotNull().forEach { d ->
            val r = File(d.absolutePath.substringBefore("/Android/data"))
            if (r.absolutePath != racine.absolutePath && r.exists() && l.none { it.racine.absolutePath == r.absolutePath })
                l.add(Volume("Carte SD / USB (" + r.name + ")", "💾", r))
        }
        return l
    }

    fun racineDe(ctx: Context, f: File): File =
        volumes(ctx).map { it.racine }.filter { f.absolutePath == it.absolutePath || f.absolutePath.startsWith(it.absolutePath + "/") }
            .maxByOrNull { it.absolutePath.length } ?: racine

    fun lister(dossier: File, caches: Boolean): List<Element> {
        val liste = dossier.listFiles() ?: return emptyList()
        return liste.filter { caches || !it.name.startsWith(".") }.map { versElement(it) }
    }

    fun versElement(f: File): Element {
        val d = f.isDirectory
        return Element(f, f.name, d, if (d) 0L else f.length(), f.lastModified(), if (d) (f.list()?.size ?: 0) else 0)
    }

    fun espace(f: File = racine): Pair<Long, Long> = try {
        val s = StatFs(f.path); Pair(s.availableBytes, s.totalBytes)
    } catch (e: Exception) { Pair(0L, 0L) }

    fun nomLibre(dossier: File, nom: String): File {
        var cible = File(dossier, nom)
        if (!cible.exists()) return cible
        val estFichier = nom.contains('.') && !nom.startsWith(".")
        val base = if (estFichier) nom.substringBeforeLast('.') else nom
        val ext = if (estFichier) "." + nom.substringAfterLast('.') else ""
        var i = 2
        while (cible.exists()) { cible = File(dossier, "$base ($i)$ext"); i++ }
        return cible
    }

    fun tailleTotale(f: File): Long = if (f.isFile) f.length() else (f.listFiles()?.sumOf { tailleTotale(it) } ?: 0L)

    private fun lireIndex(): JSONObject = try { if (index.exists()) JSONObject(index.readText()) else JSONObject() } catch (e: Exception) { JSONObject() }
    private fun ecrireIndex(j: JSONObject) { corbeille.mkdirs(); index.writeText(j.toString()) }

    fun versCorbeille(f: File): File? {
        corbeille.mkdirs()
        val dest = File(corbeille, "${System.currentTimeMillis()}__${f.name}")
        if (!deplacer(f, dest)) return null
        val j = lireIndex(); j.put(dest.name, f.absolutePath); ecrireIndex(j)
        return dest
    }

    fun origine(fDansCorbeille: File): File? {
        val p = lireIndex().optString(fDansCorbeille.name, "")
        return if (p.isEmpty()) null else File(p)
    }

    fun restaurer(fDansCorbeille: File): File? {
        val o = origine(fDansCorbeille) ?: File(racine, fDansCorbeille.name.substringAfter("__"))
        o.parentFile?.mkdirs()
        val dest = nomLibre(o.parentFile ?: racine, o.name)
        if (!deplacer(fDansCorbeille, dest)) return null
        val j = lireIndex(); j.remove(fDansCorbeille.name); ecrireIndex(j)
        return dest
    }

    fun oublier(fDansCorbeille: File) { val j = lireIndex(); j.remove(fDansCorbeille.name); ecrireIndex(j) }

    fun deplacer(src: File, dest: File): Boolean {
        if (src.renameTo(dest)) return true
        return try {
            if (src.isDirectory) { src.copyRecursively(dest, overwrite = false); src.deleteRecursively() }
            else { src.copyTo(dest, overwrite = false); src.delete() }
        } catch (e: Exception) { false }
    }

    fun lireTexte(f: File, max: Int = 3 * 1024 * 1024): String {
        if (f.length() <= max) return f.readText()
        val b = ByteArray(max); f.inputStream().use { it.read(b) }
        return String(b) + "\n\n… (fichier coupé : seuls les 3 premiers Mo sont affichés)"
    }
}

// --- Miniatures des photos et vidéos ---
object Miniatures {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun charger(f: File, cat: Categorie): Bitmap? {
        val cle = f.absolutePath + ":" + f.lastModified()
        cache.get(cle)?.let { return it }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val b = try {
            when (cat) {
                Categorie.IMAGE -> ThumbnailUtils.createImageThumbnail(f, Size(256, 256), null)
                Categorie.VIDEO -> ThumbnailUtils.createVideoThumbnail(f, Size(256, 256), null)
                else -> null
            }
        } catch (e: Exception) { null } ?: return null
        cache.put(cle, b)
        return b
    }

    fun grandeImage(f: File, max: Int = 2048): Bitmap? = try {
        val o = BitmapFactory.Options(); o.inJustDecodeBounds = true
        BitmapFactory.decodeFile(f.absolutePath, o)
        var e = 1
        while (o.outWidth / e > max || o.outHeight / e > max) e *= 2
        val o2 = BitmapFactory.Options(); o2.inSampleSize = e
        BitmapFactory.decodeFile(f.absolutePath, o2)
    } catch (e: Exception) { null }
}

// --- Sécurité : analyse, empreinte, quarantaine ---
object Securite {
    private val programmes = setOf("exe", "scr", "bat", "cmd", "com", "pif", "vbs", "jse", "wsf", "msi", "jar", "apk", "ps1", "hta", "lnk")
    private val leurres = setOf("pdf", "doc", "docx", "jpg", "jpeg", "png", "mp4", "mp3", "xls", "xlsx", "txt", "ppt", "pptx")

    fun analyser(f: File): Verdict {
        val raisons = mutableListOf<String>()
        var niveau = 0
        val nom = f.name.lowercase(Locale.ROOT)
        val ext = nom.substringAfterLast('.', "")
        val morceaux = nom.split('.')
        if (morceaux.size >= 3 && morceaux[morceaux.size - 2] in leurres && ext in programmes) {
            niveau = 2; raisons.add("Double extension « .${morceaux[morceaux.size - 2]}.$ext » : un programme se cache derrière un faux document")
        }
        try {
            val tete = ByteArray(8)
            f.inputStream().use { it.read(tete) }
            val mz = tete[0] == 'M'.code.toByte() && tete[1] == 'Z'.code.toByte()
            if (mz && ext !in setOf("exe", "dll", "sys", "scr", "com")) { niveau = 2; raisons.add("C'est un programme Windows déguisé en .$ext") }
            else if (mz) { niveau = maxOf(niveau, 1); raisons.add("Programme Windows : il ne fonctionne pas sur Android, ne l'envoie pas à un ordinateur sans le vérifier") }
            val zip = tete[0] == 'P'.code.toByte() && tete[1] == 'K'.code.toByte()
            if (zip) {
                ZipFile(f).use { z ->
                    val noms = z.entries().asSequence().map { it.name }.take(20000).toList()
                    if ("AndroidManifest.xml" in noms && ext !in setOf("apk", "apks", "xapk", "aab")) { niveau = 2; raisons.add("C'est une application Android déguisée en .$ext") }
                    if (noms.any { it.endsWith("vbaProject.bin") }) { niveau = maxOf(niveau, 1); raisons.add("Contient des macros (petits programmes cachés dans un document Office)") }
                }
            }
            if (ext == "pdf") {
                val n = minOf(f.length(), 3L * 1024 * 1024).toInt()
                val b = ByteArray(n); f.inputStream().use { it.read(b) }
                val t = String(b, Charsets.ISO_8859_1)
                if (t.contains("/JavaScript") || t.contains("/JS ") || t.contains("/JS(") || t.contains("/Launch")) {
                    niveau = maxOf(niveau, 1); raisons.add("Ce PDF contient du code (JavaScript ou lancement de programme)")
                }
            }
        } catch (e: Exception) { }
        if (ext in setOf("docm", "xlsm", "pptm")) { niveau = maxOf(niveau, 1); raisons.add("Document Office avec macros") }
        if (ext == "apk" && niveau == 0) { niveau = 1; raisons.add("Application à installer : vérifie qu'elle vient d'une source sûre") }
        if (raisons.isEmpty()) raisons.add("Aucun danger trouvé")
        return Verdict(niveau, raisons)
    }

    fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { e -> val t = ByteArray(256 * 1024); while (true) { val n = e.read(t); if (n < 0) break; md.update(t, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun empreinteRapide(f: File): String {
        if (f.length() <= 50L * 1024 * 1024) return sha256(f)
        val md = MessageDigest.getInstance("SHA-256")
        val t = ByteArray(128 * 1024)
        java.io.RandomAccessFile(f, "r").use { r ->
            r.readFully(t); md.update(t)
            r.seek(f.length() - t.size); r.readFully(t); md.update(t)
        }
        md.update(f.length().toString().toByteArray())
        return "r" + md.digest().joinToString("") { "%02x".format(it) }
    }

    // Quarantaine : dossier privé de l'application, invisible pour les autres
    fun dossierQuarantaine(ctx: Context): File = File(ctx.filesDir, "quarantaine").apply { mkdirs() }

    fun listeQuarantaine(ctx: Context): List<ElementQuarantaine> {
        val p = ctx.getSharedPreferences("lushi_explorer", Context.MODE_PRIVATE)
        val j = try { JSONArray(p.getString("quarantaine", "[]")) } catch (e: Exception) { JSONArray() }
        return (0 until j.length()).map { i -> val o = j.getJSONObject(i)
            ElementQuarantaine(o.getString("s"), o.getString("n"), o.getString("o"), o.optString("r"), o.optLong("d")) }
            .filter { File(dossierQuarantaine(ctx), it.stockage).exists() }
    }

    private fun ecrireQuarantaine(ctx: Context, l: List<ElementQuarantaine>) {
        val j = JSONArray()
        l.forEach { j.put(JSONObject().put("s", it.stockage).put("n", it.nom).put("o", it.origine).put("r", it.raison).put("d", it.date)) }
        ctx.getSharedPreferences("lushi_explorer", Context.MODE_PRIVATE).edit().putString("quarantaine", j.toString()).apply()
    }

    fun mettreEnQuarantaine(ctx: Context, f: File, raison: String): Boolean {
        val s = UUID.randomUUID().toString()
        if (!Stockage.deplacer(f, File(dossierQuarantaine(ctx), s))) return false
        ecrireQuarantaine(ctx, listeQuarantaine(ctx) + ElementQuarantaine(s, f.name, f.absolutePath, raison, System.currentTimeMillis()))
        return true
    }

    fun sortirDeQuarantaine(ctx: Context, e: ElementQuarantaine): File? {
        val o = File(e.origine); o.parentFile?.mkdirs()
        val dest = Stockage.nomLibre(o.parentFile ?: Stockage.racine, e.nom)
        if (!Stockage.deplacer(File(dossierQuarantaine(ctx), e.stockage), dest)) return null
        ecrireQuarantaine(ctx, listeQuarantaine(ctx).filter { it.stockage != e.stockage })
        return dest
    }

    fun detruire(ctx: Context, e: ElementQuarantaine) {
        File(dossierQuarantaine(ctx), e.stockage).delete()
        ecrireQuarantaine(ctx, listeQuarantaine(ctx).filter { it.stockage != e.stockage })
    }
}

// --- Crypto : clé protégée par le Keystore Android (elle ne quitte jamais la puce) ---
object Crypto {
    private const val ALIAS = "lushi_explorer_cle"

    private fun cle(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null)
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build()
        )
        return g.generateKey()
    }

    fun chiffrer(data: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, cle())
        return c.iv + c.doFinal(data)
    }

    fun dechiffrer(b: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, cle(), GCMParameterSpec(128, b, 0, 12))
        return c.doFinal(b, 12, b.size - 12)
    }

    fun chiffrerTexte(t: String): String = Base64.encodeToString(chiffrer(t.toByteArray()), Base64.NO_WRAP)
    fun dechiffrerTexte(t: String): String = String(dechiffrer(Base64.decode(t, Base64.NO_WRAP)))

    // Fichiers : par morceaux de 1 Mo, pour les grosses vidéos sans saturer la mémoire
    fun chiffrerFichier(src: File, dest: File, avance: (Long) -> Unit) {
        DataOutputStream(FileOutputStream(dest).buffered()).use { s ->
            s.writeInt(0x4C585031)
            src.inputStream().use { e ->
                val t = ByteArray(1024 * 1024)
                while (true) {
                    var n = 0
                    while (n < t.size) { val r = e.read(t, n, t.size - n); if (r < 0) break; n += r }
                    if (n == 0) break
                    val c = chiffrer(t.copyOf(n)); s.writeInt(c.size); s.write(c); avance(n.toLong())
                    if (n < t.size) break
                }
            }
        }
    }

    fun dechiffrerFichier(src: File, dest: File) {
        DataInputStream(FileInputStream(src).buffered()).use { e ->
            if (e.readInt() != 0x4C585031) throw IllegalStateException("Fichier privé abîmé")
            FileOutputStream(dest).use { s ->
                while (true) {
                    val n = try { e.readInt() } catch (x: java.io.EOFException) { break }
                    val c = ByteArray(n); e.readFully(c); s.write(dechiffrer(c))
                }
            }
        }
    }

    fun empreintePin(pin: String, sel: ByteArray): String {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return Base64.encodeToString(f.generateSecret(PBEKeySpec(pin.toCharArray(), sel, 120000, 256)).encoded, Base64.NO_WRAP)
    }
}

// --- Archives ZIP ---
object Archives {
    fun compresser(sources: List<File>, dest: File, avance: (String) -> Unit) {
        ZipOutputStream(FileOutputStream(dest).buffered()).use { z ->
            fun ajouter(f: File, chemin: String) {
                if (f.isDirectory) {
                    z.putNextEntry(ZipEntry("$chemin/")); z.closeEntry()
                    f.listFiles()?.forEach { ajouter(it, chemin + "/" + it.name) }
                } else {
                    avance(f.name)
                    z.putNextEntry(ZipEntry(chemin)); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
                }
            }
            sources.forEach { ajouter(it, it.name) }
        }
    }

    fun extraire(zip: File, dest: File, avance: (String) -> Unit): Int {
        var n = 0
        val base = dest.canonicalPath
        ZipInputStream(FileInputStream(zip).buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val f = File(dest, e.name)
                if (!f.canonicalPath.startsWith(base + File.separator) && f.canonicalPath != base) continue
                if (e.isDirectory) f.mkdirs()
                else { f.parentFile?.mkdirs(); avance(e.name); FileOutputStream(f).use { z.copyTo(it) }; n++ }
            }
        }
        return n
    }
}

// --- GitHub : chaque dépôt devient un disque ---
object GitHub {
    fun enc(chemin: String): String = chemin.split('/').filter { it.isNotEmpty() }.joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    private fun connexion(methode: String, chemin: String, jeton: String, brut: Boolean): HttpURLConnection {
        val c = URL("https://api.github.com$chemin").openConnection() as HttpURLConnection
        c.requestMethod = methode; c.connectTimeout = 20000; c.readTimeout = 120000
        c.setRequestProperty("Authorization", "Bearer $jeton")
        c.setRequestProperty("Accept", if (brut) "application/vnd.github.raw" else "application/vnd.github+json")
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        return c
    }

    fun requete(methode: String, chemin: String, jeton: String, corps: String? = null): Pair<Int, String> {
        val c = connexion(methode, chemin, jeton, false)
        if (corps != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(corps.toByteArray()) } }
        val code = c.responseCode
        val t = (if (code in 200..299) c.inputStream else c.errorStream)?.use { String(it.readBytes()) } ?: ""
        c.disconnect()
        return Pair(code, t)
    }

    fun telecharger(chemin: String, jeton: String, dest: File): Int {
        val c = connexion("GET", chemin, jeton, true)
        val code = c.responseCode
        if (code in 200..299) c.inputStream.use { e -> FileOutputStream(dest).use { e.copyTo(it) } }
        c.disconnect()
        return code
    }

    fun message(code: Int, t: String): String = when (code) {
        401 -> "Jeton refusé ou expiré"
        403 -> "Accès refusé : le jeton n'a pas la permission (Contents : Read and write)"
        404 -> "Dépôt ou fichier introuvable, ou le jeton n'a pas accès à ce dépôt"
        else -> try { JSONObject(t).optString("message", "Erreur $code") } catch (e: Exception) { "Erreur $code" }
    }

    fun lister(d: Depot, jeton: String, chemin: String): List<ElementGh> {
        val (code, t) = requete("GET", "/repos/${d.proprio}/${d.repo}/contents/${enc(chemin)}?ref=${URLEncoder.encode(d.branche, "UTF-8")}", jeton)
        if (code !in 200..299) throw IllegalStateException(message(code, t))
        val a = if (t.trim().startsWith("[")) JSONArray(t) else JSONArray().put(JSONObject(t))
        return (0 until a.length()).map { i -> val o = a.getJSONObject(i)
            ElementGh(o.getString("name"), o.getString("path"), o.optString("type") == "dir", o.optLong("size")) }
            .sortedWith(compareByDescending<ElementGh> { it.dossier }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.nom })
    }

    fun envoyer(d: Depot, jeton: String, chemin: String, f: File) {
        if (f.length() > 50L * 1024 * 1024) throw IllegalStateException("${f.name} : plus de 50 Mo, trop gros pour GitHub")
        val base = "/repos/${d.proprio}/${d.repo}/contents/${enc(chemin)}"
        val (c0, t0) = requete("GET", base + "?ref=" + URLEncoder.encode(d.branche, "UTF-8"), jeton)
        val corps = JSONObject().put("message", "Lushi Explorer : ${f.name}").put("branch", d.branche)
            .put("content", Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
        if (c0 in 200..299) try { corps.put("sha", JSONObject(t0).getString("sha")) } catch (e: Exception) { }
        val (c, t) = requete("PUT", base, jeton, corps.toString())
        if (c !in 200..299) throw IllegalStateException(message(c, t))
    }

    fun executions(d: Depot, jeton: String): List<Execution> {
        val (code, t) = requete("GET", "/repos/${d.proprio}/${d.repo}/actions/runs?per_page=10", jeton)
        if (code !in 200..299) throw IllegalStateException(message(code, t))
        val a = JSONObject(t).getJSONArray("workflow_runs")
        return (0 until a.length()).map { i -> val o = a.getJSONObject(i)
            Execution(o.optString("name") + " #" + o.optInt("run_number"), o.optString("status"), o.optString("conclusion"), o.optString("created_at").replace("T", " ").take(16), o.optString("html_url")) }
    }
}

// --- Partage Wi-Fi : un petit serveur, l'autre appareil n'a besoin que d'un navigateur ---
class ServeurWifi(private val dossier: File, private val recu: (String) -> Unit) {
    private var socket: ServerSocket? = null
    @Volatile var actif = false

    fun demarrer(port: Int) {
        socket = ServerSocket(port); actif = true
        thread(isDaemon = true) {
            while (actif) {
                try { val s = socket!!.accept(); thread(isDaemon = true) { servir(s) } } catch (e: Exception) { if (!actif) break }
            }
        }
    }

    fun arreter() { actif = false; try { socket?.close() } catch (e: Exception) { } }

    private fun servir(s: Socket) {
        try {
            s.soTimeout = 60000
            val entree = BufferedInputStream(s.getInputStream())
            val tete = StringBuilder()
            while (!tete.endsWith("\r\n\r\n") && tete.length < 16384) { val c = entree.read(); if (c < 0) break; tete.append(c.toChar()) }
            val lignes = tete.toString().split("\r\n")
            val premiere = lignes.firstOrNull()?.split(" ") ?: return
            if (premiere.size < 2) return
            val methode = premiere[0]; val cible = premiere[1]
            val entetes = lignes.drop(1).mapNotNull { l -> val i = l.indexOf(':'); if (i > 0) l.substring(0, i).trim().lowercase(Locale.ROOT) to l.substring(i + 1).trim() else null }.toMap()
            val sortie = s.getOutputStream()
            fun repondre(code: String, type: String, corps: ByteArray) {
                sortie.write("HTTP/1.1 $code\r\nContent-Type: $type\r\nContent-Length: ${corps.size}\r\nConnection: close\r\n\r\n".toByteArray()); sortie.write(corps); sortie.flush()
            }
            when {
                methode == "GET" && (cible == "/" || cible.startsWith("/?")) -> repondre("200 OK", "text/html; charset=utf-8", page().toByteArray())
                methode == "GET" && cible.startsWith("/f/") -> {
                    val f = File(dossier, File(URLDecoder.decode(cible.removePrefix("/f/"), "UTF-8")).name)
                    if (!f.isFile) { repondre("404 Not Found", "text/plain", "Introuvable".toByteArray()); return }
                    val nomEnc = URLEncoder.encode(f.name, "UTF-8").replace("+", "%20")
                    sortie.write("HTTP/1.1 200 OK\r\nContent-Type: ${mimeDe(f)}\r\nContent-Length: ${f.length()}\r\nContent-Disposition: attachment; filename*=UTF-8''$nomEnc\r\nConnection: close\r\n\r\n".toByteArray())
                    f.inputStream().use { it.copyTo(sortie) }; sortie.flush()
                }
                methode == "PUT" && cible.startsWith("/envoi?nom=") -> {
                    val nom = File(URLDecoder.decode(cible.substringAfter("nom="), "UTF-8")).name.ifEmpty { "fichier" }
                    var reste = entetes["content-length"]?.toLongOrNull() ?: 0L
                    val dest = Stockage.nomLibre(dossier, nom)
                    FileOutputStream(dest).use { o ->
                        val t = ByteArray(256 * 1024)
                        while (reste > 0) { val n = entree.read(t, 0, minOf(t.size.toLong(), reste).toInt()); if (n < 0) break; o.write(t, 0, n); reste -= n }
                    }
                    recu(dest.name)
                    repondre("200 OK", "text/plain", "ok".toByteArray())
                }
                else -> repondre("404 Not Found", "text/plain", "Introuvable".toByteArray())
            }
        } catch (e: Exception) { } finally { try { s.close() } catch (e: Exception) { } }
    }

    private fun page(): String {
        val l = dossier.listFiles()?.filter { it.isFile && !it.name.startsWith(".") }?.sortedBy { it.name.lowercase(Locale.ROOT) } ?: emptyList()
        val lignes = l.joinToString("") { f ->
            val n = f.name.replace("&", "&amp;").replace("<", "&lt;")
            "<a class='f' href='/f/" + URLEncoder.encode(f.name, "UTF-8").replace("+", "%20") + "'><b>" + n + "</b><span>" + taille(f.length()) + "</span></a>"
        }
        return "<!DOCTYPE html><html lang='fr'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>Lushi Explorer</title>" +
            "<style>body{font-family:system-ui,sans-serif;margin:0;background:#F1F5F9;color:#0F172A}header{background:#0B3B46;color:#fff;padding:16px}header b{font-size:20px}" +
            ".c{background:#fff;margin:12px;border-radius:14px;padding:14px}.f{display:flex;justify-content:space-between;gap:10px;padding:12px 4px;border-bottom:1px solid #e2e8f0;color:#0E7490;text-decoration:none}" +
            ".f span{color:#64748B;white-space:nowrap}button{background:#F59E0B;border:0;border-radius:10px;padding:12px 16px;font-weight:700;font-size:15px}</style></head><body>" +
            "<header><b>Lushi Explorer</b><br>Dossier partagé : " + dossier.name.replace("<", "&lt;") + "</header>" +
            "<div class='c'><b>Envoyer des fichiers vers le téléphone</b><br><br><input type='file' multiple id='e'><br><br><button onclick='envoyer()'>Envoyer</button><div id='m'></div></div>" +
            "<div class='c'><b>Fichiers à télécharger (" + l.size + ")</b>" + lignes + "</div>" +
            "<script>async function envoyer(){const L=[...document.getElementById('e').files];for(const x of L){document.getElementById('m').textContent='Envoi de '+x.name+'…';" +
            "await fetch('/envoi?nom='+encodeURIComponent(x.name),{method:'PUT',body:x})}document.getElementById('m').textContent='Terminé';setTimeout(()=>location.reload(),800)}</script></body></html>"
    }

    companion object {
        fun adresseIp(): String? = try {
            NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        } catch (e: Exception) { null }
    }
}

// --- Bilan du téléphone (tableau de bord) ---
object Analyse {
    fun bilan(racine: File, progres: (Int) -> Unit, continuer: () -> Boolean): Bilan {
        val parCat = mutableMapOf<Categorie, Long>()
        val tous = mutableListOf<Element>()
        var total = 0L
        val exclus = setOf(File(racine, "Android/data").absolutePath, File(racine, "Android/obb").absolutePath, Stockage.corbeille.absolutePath)
        racine.walkTopDown().onEnter { !it.name.startsWith(".") && it.absolutePath !in exclus }.forEach { f ->
            if (!continuer()) return@forEach
            if (f.isFile) {
                val e = Element(f, f.name, false, f.length(), f.lastModified(), 0)
                val c = Categorie.de(e.ext)
                parCat[c] = (parCat[c] ?: 0L) + e.taille; total += e.taille
                tous.add(e)
                if (tous.size % 500 == 0) progres(tous.size)
            }
        }
        val gros = tous.filter { it.taille >= 50L * 1024 * 1024 }.sortedByDescending { it.taille }.take(30)
        val candidats = tous.filter { it.taille >= 1024 * 1024 }.groupBy { it.taille }.values.filter { it.size > 1 }.flatten().take(3000)
        val parEmpreinte = mutableMapOf<String, MutableList<Element>>()
        candidats.forEachIndexed { i, e ->
            if (!continuer()) return@forEachIndexed
            if (i % 20 == 0) progres(-(i + 1))
            try { parEmpreinte.getOrPut(Securite.empreinteRapide(e.fichier)) { mutableListOf() }.add(e) } catch (x: Exception) { }
        }
        val doublons = parEmpreinte.values.filter { it.size > 1 }.map { g -> g.sortedBy { it.modifie } }.sortedByDescending { it[0].taille * (it.size - 1) }
        val dl = File(racine, Environment.DIRECTORY_DOWNLOADS).absolutePath
        val recents = tous.filter { it.chemin.startsWith(dl) }.sortedByDescending { it.modifie }.take(10)
        return Bilan(parCat, gros, doublons, recents, tous.size, total)
    }
}

// ============================================================================
// 3. LOGIQUE : ExplorerVM
// ============================================================================
class ExplorerVM(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication<Application>()
    val prefs = app.getSharedPreferences("lushi_explorer", Context.MODE_PRIVATE)

    // --- Réglages ---
    var theme by mutableStateOf(prefs.getString("theme", "auto") ?: "auto")
    var tailleIcones by mutableStateOf(prefs.getInt("tailleIcones", 56))
    var modeDev by mutableStateOf(prefs.getBoolean("modeDev", true))
    var verrouActif by mutableStateOf(prefs.getBoolean("verrou", false))
    fun regler(cle: String, v: Any) {
        val e = prefs.edit()
        when (v) { is String -> e.putString(cle, v); is Int -> e.putInt(cle, v); is Boolean -> e.putBoolean(cle, v) }
        e.apply()
    }

    // --- État de l'explorateur ---
    var acces by mutableStateOf(false)
    var ecran by mutableStateOf(Ecran.EXPLORER)
    var dossier by mutableStateOf(Stockage.racine)
    var elements by mutableStateOf(listOf<Element>())
    var chargement by mutableStateOf(false)
    var selection by mutableStateOf(setOf<String>())
    var vue by mutableStateOf(try { Vue.valueOf(prefs.getString("vue", "GRILLE") ?: "GRILLE") } catch (e: Exception) { Vue.GRILLE })
    var tri by mutableStateOf(try { Tri.valueOf(prefs.getString("tri", "NOM") ?: "NOM") } catch (e: Exception) { Tri.NOM })
    var triInverse by mutableStateOf(prefs.getBoolean("triInverse", false))
    var caches by mutableStateOf(prefs.getBoolean("caches", false))
    var filtre by mutableStateOf("")
    var resultats by mutableStateOf<List<Element>?>(null)
    var pressePapiers by mutableStateOf<PressePapiers?>(null)
    var conflit by mutableStateOf<Conflit?>(null)
    var tache by mutableStateOf<Tache?>(null)
    var message by mutableStateOf<String?>(null)
    var espace by mutableStateOf(Pair(0L, 0L))
    var epingles by mutableStateOf(prefs.getStringSet("epingles", emptySet())?.toList()?.sorted() ?: emptyList())
    var volumes by mutableStateOf(listOf<Volume>())
    var lecteur by mutableStateOf<File?>(null)
    var editeur by mutableStateOf<File?>(null)
    var alerte by mutableStateOf<Pair<File, Verdict>?>(null)

    // --- Onglets ---
    var onglets by mutableStateOf(listOf(Onglet(Stockage.racine)))
    var actif by mutableStateOf(0)
    private val ongletCourant: Onglet get() = onglets[actif.coerceIn(0, onglets.size - 1)]
    var peutReculer by mutableStateOf(false)
    var peutAvancer by mutableStateOf(false)

    private val annulables = ArrayDeque<Action>()
    var dernierAnnulable by mutableStateOf<String?>(null)
    private var travail: Job? = null
    private var recherche: Job? = null

    val dansCorbeille: Boolean get() = dossier.absolutePath == Stockage.corbeille.absolutePath

    fun raccourcis(): List<Raccourci> {
        val r = Stockage.racine
        return listOf(
            Raccourci("📥", "Téléchargements", File(r, Environment.DIRECTORY_DOWNLOADS)),
            Raccourci("📄", "Documents", File(r, Environment.DIRECTORY_DOCUMENTS)),
            Raccourci("📷", "Appareil photo", File(r, "DCIM/Camera")),
            Raccourci("🖼️", "Images", File(r, Environment.DIRECTORY_PICTURES)),
            Raccourci("💬", "WhatsApp", File(r, "Android/media/com.whatsapp/WhatsApp/Media")),
            Raccourci("🎵", "Musique", File(r, Environment.DIRECTORY_MUSIC)),
            Raccourci("🎬", "Films", File(r, Environment.DIRECTORY_MOVIES))
        ).filter { it.dossier.exists() }
    }

    fun verifierAcces() {
        acces = Stockage.aAcces(ctx)
        if (acces) { volumes = Stockage.volumes(ctx); actualiser() }
    }

    // --- Navigation ---
    fun ouvrirDossier(f: File, historique: Boolean = true) {
        if (!f.isDirectory) return
        ecran = Ecran.EXPLORER
        val o = ongletCourant
        if (historique && f.absolutePath != dossier.absolutePath) { o.precedents.addLast(dossier); o.suivants.clear() }
        dossier = f; o.dossier = f
        selection = emptySet(); filtre = ""; resultats = null
        majHistorique(); actualiser()
    }

    fun reculer(): Boolean {
        val o = ongletCourant
        val p = o.precedents.removeLastOrNull() ?: return false
        o.suivants.addLast(dossier); dossier = p; o.dossier = p
        selection = emptySet(); filtre = ""; resultats = null
        majHistorique(); actualiser(); return true
    }

    fun avancer() {
        val o = ongletCourant
        val s = o.suivants.removeLastOrNull() ?: return
        o.precedents.addLast(dossier); dossier = s; o.dossier = s
        selection = emptySet(); filtre = ""; resultats = null
        majHistorique(); actualiser()
    }

    fun racineActuelle(): File = Stockage.racineDe(ctx, dossier)

    fun monter() {
        if (dossier.absolutePath == racineActuelle().absolutePath) return
        dossier.parentFile?.let { ouvrirDossier(it) }
    }

    private fun majHistorique() { peutReculer = ongletCourant.precedents.isNotEmpty(); peutAvancer = ongletCourant.suivants.isNotEmpty() }

    fun nouvelOnglet(f: File = dossier) {
        onglets = onglets + Onglet(f); actif = onglets.size - 1
        dossier = f; selection = emptySet(); filtre = ""; resultats = null; ecran = Ecran.EXPLORER
        majHistorique(); actualiser()
    }

    fun changerOnglet(i: Int) {
        if (i !in onglets.indices) return
        actif = i; dossier = onglets[i].dossier; selection = emptySet(); filtre = ""; resultats = null; ecran = Ecran.EXPLORER
        majHistorique(); actualiser()
    }

    fun fermerOnglet(i: Int) {
        if (onglets.size <= 1) return
        onglets = onglets.filterIndexed { k, _ -> k != i }
        changerOnglet(if (actif >= onglets.size) onglets.size - 1 else if (i < actif) actif - 1 else actif.coerceAtMost(onglets.size - 1))
    }

    fun actualiser() {
        val d = dossier
        chargement = true
        viewModelScope.launch {
            val l = withContext(Dispatchers.IO) { Stockage.lister(d, caches || d.absolutePath == Stockage.corbeille.absolutePath).filter { it.nom != ".index.json" } }
            if (d.absolutePath == dossier.absolutePath) {
                elements = trier(l)
                val vivants = l.map { it.chemin }.toSet()
                selection = selection.filter { it in vivants }.toSet()
            }
            espace = withContext(Dispatchers.IO) { Stockage.espace(Stockage.racineDe(ctx, d)) }
            chargement = false
        }
    }

    fun trier(l: List<Element>): List<Element> {
        val c: Comparator<Element> = when (tri) {
            Tri.NOM -> compareBy<Element, String>(String.CASE_INSENSITIVE_ORDER) { it.nom }
            Tri.DATE -> compareBy<Element> { it.modifie }
            Tri.TAILLE -> compareBy<Element> { it.taille }
            Tri.TYPE -> compareBy<Element> { it.ext }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.nom }
        }
        val decroissant = tri == Tri.DATE || tri == Tri.TAILLE
        val c2 = if (decroissant != triInverse) c.reversed() else c
        return l.sortedWith(compareByDescending<Element> { it.dossier }.then(c2))
    }

    fun changerTri(t: Tri) {
        if (tri == t) triInverse = !triInverse else { tri = t; triInverse = false }
        regler("tri", tri.name); regler("triInverse", triInverse)
        elements = trier(elements); resultats = resultats?.let { trier(it) }
    }

    fun changerVue(v: Vue) { vue = v; regler("vue", v.name) }
    fun basculerCaches() { caches = !caches; regler("caches", caches); actualiser() }

    fun visibles(): List<Element> {
        resultats?.let { return it }
        if (filtre.isBlank()) return elements
        val q = filtre.trim().lowercase(Locale.ROOT)
        return elements.filter { it.nom.lowercase(Locale.ROOT).contains(q) }
    }

    fun chercherPartout() {
        val q = filtre.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return
        recherche?.cancel()
        val depart = dossier
        tache = Tache("Recherche de « $q »", -1f, depart.name)
        recherche = viewModelScope.launch {
            val trouves = mutableListOf<Element>()
            withContext(Dispatchers.IO) {
                depart.walkTopDown().maxDepth(14).onEnter { !it.name.startsWith(".") || caches }.forEach { f ->
                    if (!isActive || trouves.size >= 500) return@forEach
                    if (f != depart && f.name.lowercase(Locale.ROOT).contains(q)) trouves.add(Stockage.versElement(f))
                }
            }
            resultats = trier(trouves); tache = null
            message = "${trouves.size} résultat(s)" + if (trouves.size >= 500) " (500 premiers)" else ""
        }
    }

    fun finRecherche() { recherche?.cancel(); resultats = null; filtre = ""; tache = null }

    // --- Sélection ---
    fun basculer(e: Element) { selection = if (e.chemin in selection) selection - e.chemin else selection + e.chemin }
    fun toutSelectionner() { selection = visibles().map { it.chemin }.toSet() }
    fun aucun() { selection = emptySet() }
    fun selectionnes(): List<File> = selection.map { File(it) }

    // --- Ouvrir : lecteur intégré, avec contrôle de sécurité ---
    fun ouvrir(f: File, ctxUi: Context) {
        viewModelScope.launch {
            val v = withContext(Dispatchers.IO) { Securite.analyser(f) }
            if (v.niveau >= 2) { alerte = Pair(f, v); return@launch }
            ouvrirSansControle(f, ctxUi)
        }
    }

    fun ouvrirSansControle(f: File, ctxUi: Context) {
        val ext = f.extension.lowercase(Locale.ROOT)
        val cat = Categorie.de(ext)
        when {
            ext == "pdf" || cat == Categorie.IMAGE || cat == Categorie.VIDEO || cat == Categorie.AUDIO -> lecteur = f
            ext in EXT_TEXTE && f.length() < 3L * 1024 * 1024 -> lecteur = f
            else -> ouvrirFichier(ctxUi, f)
        }
    }

    // --- Presse-papiers ---
    fun copier(couper: Boolean) {
        val l = selectionnes(); if (l.isEmpty()) return
        pressePapiers = PressePapiers(l, couper); selection = emptySet()
        message = (if (couper) "✂️ Coupé : " else "📋 Copié : ") + l.size + " élément(s). Va dans un dossier et appuie sur Coller."
    }

    fun coller() {
        val pp = pressePapiers ?: return
        val dest = dossier
        if (pp.fichiers.any { dest.absolutePath == it.absolutePath || dest.absolutePath.startsWith(it.absolutePath + "/") }) {
            message = "Impossible : la destination est à l'intérieur de ce que tu colles."; return
        }
        val deja = pp.fichiers.filter { File(dest, it.name).exists() && !(pp.couper && it.parentFile?.absolutePath == dest.absolutePath) }.map { it.name }
        if (deja.isNotEmpty()) conflit = Conflit(pp, deja) else executerCollage(pp, "deux")
    }

    // choix : "remplacer", "deux" (garder les deux), "ignorer"
    fun executerCollage(pp: PressePapiers, choix: String) {
        conflit = null
        val dest = dossier
        travail = viewModelScope.launch {
            val total = withContext(Dispatchers.IO) { pp.fichiers.sumOf { Stockage.tailleTotale(it) } }.coerceAtLeast(1L)
            var fait = 0L
            val paires = mutableListOf<Pair<File, File>>()
            var erreurs = 0; var ignores = 0
            val titre = if (pp.couper) "Déplacement" else "Copie"
            tache = Tache(titre, 0f, "")
            withContext(Dispatchers.IO) {
                for (src in pp.fichiers) {
                    if (!isActive) break
                    if (pp.couper && src.parentFile?.absolutePath == dest.absolutePath) continue
                    val existe = File(dest, src.name)
                    val cible = when {
                        !existe.exists() -> existe
                        choix == "ignorer" -> { ignores++; null }
                        choix == "remplacer" -> { Stockage.versCorbeille(existe); existe }
                        else -> Stockage.nomLibre(dest, src.name)
                    } ?: continue
                    try {
                        if (pp.couper && src.renameTo(cible)) fait += Stockage.tailleTotale(cible)
                        else {
                            copierAvecProgression(src, cible) { n -> fait += n; tache = Tache(titre, fait.toFloat() / total, src.name) }
                            if (pp.couper) src.deleteRecursively()
                        }
                        paires.add(Pair(src, cible))
                    } catch (e: Exception) { erreurs++ }
                }
            }
            if (pp.couper) { annulables.addLast(Action.Deplacer(paires)); dernierAnnulable = "Déplacer"; pressePapiers = null }
            tache = null
            message = "✅ $titre : ${paires.size} élément(s)" + (if (ignores > 0) " · $ignores ignoré(s)" else "") + (if (erreurs > 0) " · $erreurs erreur(s)" else "")
            actualiser()
        }
    }

    private fun copierAvecProgression(src: File, dest: File, avance: (Long) -> Unit) {
        if (src.isDirectory) {
            dest.mkdirs(); src.listFiles()?.forEach { copierAvecProgression(it, File(dest, it.name), avance) }
        } else {
            src.inputStream().use { entree ->
                dest.outputStream().use { sortie ->
                    val tampon = ByteArray(256 * 1024); var depuis = 0L
                    while (true) {
                        val n = entree.read(tampon); if (n < 0) break
                        sortie.write(tampon, 0, n); depuis += n
                        if (depuis > 2 * 1024 * 1024) { avance(depuis); depuis = 0 }
                    }
                    avance(depuis)
                }
            }
            dest.setLastModified(src.lastModified())
        }
    }

    fun annulerTache() { travail?.cancel(); recherche?.cancel(); tache = null; message = "Opération arrêtée"; actualiser() }

    // --- Commandes ---
    fun nouveauDossier(nom: String) {
        val n = nom.trim()
        if (n.isEmpty() || n.contains('/')) { message = "Nom non valable"; return }
        val f = File(dossier, n)
        if (f.exists()) { message = "« $n » existe déjà ici"; return }
        if (f.mkdirs()) { annulables.addLast(Action.Creer(f)); dernierAnnulable = "Créer"; message = "📁 Dossier « $n » créé"; actualiser() }
        else message = "Impossible de créer le dossier ici"
    }

    fun nouveauFichier(nom: String, contenu: String = "") {
        val n = nom.trim()
        if (n.isEmpty() || n.contains('/')) { message = "Nom non valable"; return }
        val f = Stockage.nomLibre(dossier, n)
        try {
            f.writeText(contenu)
            annulables.addLast(Action.Creer(f)); dernierAnnulable = "Créer"
            message = "📝 « ${f.name} » créé" + if (contenu.isNotEmpty()) " (${contenu.length} caractères)" else ""
            actualiser()
        } catch (e: Exception) { message = "Impossible de créer le fichier : ${e.message}" }
    }

    fun renommer(e: File, nom: String) {
        val n = nom.trim()
        if (n.isEmpty() || n.contains('/') || n == e.name) return
        val dest = File(e.parentFile, n)
        if (dest.exists()) { message = "« $n » existe déjà"; return }
        if (e.renameTo(dest)) {
            annulables.addLast(Action.Renommer(listOf(Pair(e, dest)))); dernierAnnulable = "Renommer"
            selection = emptySet(); message = "✏️ Renommé"; actualiser()
        } else message = "Impossible de renommer"
    }

    fun renommerEnLot(base: String) {
        val b = base.trim()
        if (b.isEmpty() || b.contains('/')) { message = "Nom non valable"; return }
        val l = visibles().filter { it.chemin in selection }
        val paires = mutableListOf<Pair<File, File>>()
        l.forEachIndexed { i, e ->
            val ext = if (e.dossier || e.ext.isEmpty()) "" else "." + e.ext
            val dest = Stockage.nomLibre(e.fichier.parentFile ?: dossier, "$b (${i + 1})$ext")
            if (e.fichier.renameTo(dest)) paires.add(Pair(e.fichier, dest))
        }
        annulables.addLast(Action.Renommer(paires)); dernierAnnulable = "Renommer"
        selection = emptySet(); message = "✏️ ${paires.size} élément(s) renommé(s)"; actualiser()
    }

    fun supprimer() {
        val l = selectionnes(); if (l.isEmpty()) return
        if (dansCorbeille) { effacerDefinitivement(l); return }
        viewModelScope.launch {
            val paires = withContext(Dispatchers.IO) { l.mapNotNull { f -> Stockage.versCorbeille(f)?.let { Pair(f, it) } } }
            annulables.addLast(Action.Corbeille(paires)); dernierAnnulable = "Supprimer"
            selection = emptySet()
            message = "🗑️ ${paires.size} élément(s) à la corbeille" + if (paires.size < l.size) " · ${l.size - paires.size} impossible(s)" else ""
            actualiser()
        }
    }

    fun mettreALaCorbeille(l: List<File>) {
        viewModelScope.launch {
            val paires = withContext(Dispatchers.IO) { l.mapNotNull { f -> Stockage.versCorbeille(f)?.let { Pair(f, it) } } }
            annulables.addLast(Action.Corbeille(paires)); dernierAnnulable = "Supprimer"
            message = "🗑️ ${paires.size} élément(s) à la corbeille"; actualiser()
            bilan = bilan?.let { b -> b.copy(gros = b.gros.filter { it.fichier.exists() }, doublons = b.doublons.map { g -> g.filter { it.fichier.exists() } }.filter { it.size > 1 }) }
        }
    }

    fun effacerDefinitivement(l: List<File>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { l.forEach { it.deleteRecursively(); Stockage.oublier(it) } }
            selection = emptySet(); message = "Effacé définitivement : ${l.size} élément(s)"; actualiser()
        }
    }

    fun restaurerSelection() {
        val l = selectionnes(); if (l.isEmpty()) return
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) { l.count { Stockage.restaurer(it) != null } }
            selection = emptySet(); message = "♻️ $n élément(s) remis à leur place"; actualiser()
        }
    }

    fun viderCorbeille() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Stockage.corbeille.listFiles()?.forEach { it.deleteRecursively() }; File(Stockage.corbeille, ".index.json").delete() }
            message = "Corbeille vidée"; actualiser()
        }
    }

    fun annuler() {
        val a = annulables.removeLastOrNull() ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                when (a) {
                    is Action.Renommer -> a.paires.reversed().all { (avant, apres) -> apres.renameTo(avant) }
                    is Action.Deplacer -> a.paires.all { (src, dst) -> src.parentFile?.mkdirs(); Stockage.deplacer(dst, src) }
                    is Action.Corbeille -> a.paires.all { (_, dst) -> Stockage.restaurer(dst) != null }
                    is Action.Creer -> if (a.fichier.isDirectory) a.fichier.delete() else Stockage.versCorbeille(a.fichier) != null
                }
            }
            dernierAnnulable = annulables.lastOrNull()?.libelle
            message = if (ok) "↶ Annulé : ${a.libelle.lowercase(Locale.FRANCE)}" else "Annulation incomplète"
            actualiser()
        }
    }

    fun epingler(f: File) {
        val s = epingles.toMutableSet()
        if (!s.add(f.absolutePath)) s.remove(f.absolutePath)
        epingles = s.toList().sorted(); prefs.edit().putStringSet("epingles", s).apply()
        message = if (f.absolutePath in s) "📌 Épinglé dans l'accès rapide" else "Retiré de l'accès rapide"
    }

    // --- ZIP ---
    fun compresser() {
        val l = selectionnes(); if (l.isEmpty()) return
        val dest = Stockage.nomLibre(dossier, (if (l.size == 1) l[0].nameWithoutExtension.ifEmpty { l[0].name } else "Archive") + ".zip")
        selection = emptySet()
        travail = viewModelScope.launch {
            tache = Tache("Compression", -1f, "")
            val ok = withContext(Dispatchers.IO) { try { Archives.compresser(l, dest) { n -> tache = Tache("Compression", -1f, n) }; true } catch (e: Exception) { dest.delete(); false } }
            tache = null; message = if (ok) "🗜️ « ${dest.name} » créé (${taille(dest.length())})" else "Compression impossible"; actualiser()
        }
    }

    fun extraire(zip: File) {
        val dest = Stockage.nomLibre(zip.parentFile ?: dossier, zip.nameWithoutExtension)
        selection = emptySet()
        travail = viewModelScope.launch {
            tache = Tache("Extraction", -1f, zip.name)
            val n = withContext(Dispatchers.IO) { try { dest.mkdirs(); Archives.extraire(zip, dest) { x -> tache = Tache("Extraction", -1f, x) } } catch (e: Exception) { -1 } }
            tache = null
            message = if (n >= 0) "📦 $n fichier(s) extrait(s) dans « ${dest.name} »" else "Ce ZIP est abîmé ou protégé"
            actualiser()
        }
    }

    // --- Sécurité : verrou, PIN, coffre, quarantaine ---
    var pinDefini by mutableStateOf(prefs.getString("pin", null) != null)
    var verrouille by mutableStateOf(prefs.getBoolean("verrou", false) && prefs.getString("pin", null) != null)
    var coffreOuvert by mutableStateOf(false)
    var cles by mutableStateOf(listOf<Cle>())
    private var finCache = 0L
    private var essais = 0
    private var bloqueJusque = 0L

    fun definirPin(pin: String): Boolean {
        if (!Regex("\\d{4,8}").matches(pin)) { message = "Le PIN doit avoir de 4 à 8 chiffres"; return false }
        val sel = ByteArray(16); SecureRandom().nextBytes(sel)
        prefs.edit().putString("pinSel", Base64.encodeToString(sel, Base64.NO_WRAP)).putString("pin", Crypto.empreintePin(pin, sel)).apply()
        pinDefini = true; message = "🔐 PIN enregistré"; return true
    }

    fun verifierPin(pin: String): Boolean {
        if (System.currentTimeMillis() < bloqueJusque) { message = "Trop d'essais : attends ${(bloqueJusque - System.currentTimeMillis()) / 1000 + 1} s"; return false }
        val sel = Base64.decode(prefs.getString("pinSel", "") ?: "", Base64.NO_WRAP)
        val ok = Crypto.empreintePin(pin, sel) == prefs.getString("pin", null)
        if (ok) { essais = 0; return true }
        essais++
        if (essais >= 5) bloqueJusque = System.currentTimeMillis() + 30000L * (1L shl (essais - 5).coerceAtMost(6))
        message = "PIN incorrect" + if (essais >= 5) " · attends un peu" else " ($essais/5)"
        return false
    }

    fun deverrouiller() { verrouille = false; ouvrirCoffre() }

    fun ouvrirCoffre() {
        coffreOuvert = true
        cles = try {
            val t = prefs.getString("coffre", null)
            if (t == null) emptyList() else {
                val a = JSONArray(Crypto.dechiffrerTexte(t))
                (0 until a.length()).map { i -> val o = a.getJSONObject(i); Cle(o.getString("id"), o.getString("nom"), o.optString("type", "autre"), o.getString("valeur"), o.optString("note")) }
            }
        } catch (e: Exception) { message = "Coffre illisible : ${e.message}"; emptyList() }
    }

    fun fermerCoffre() { coffreOuvert = false; cles = emptyList() }

    private fun ecrireCoffre(l: List<Cle>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("nom", it.nom).put("type", it.type).put("valeur", it.valeur).put("note", it.note)) }
        prefs.edit().putString("coffre", Crypto.chiffrerTexte(a.toString())).apply()
        cles = l
    }

    fun enregistrerCle(c: Cle) { ecrireCoffre(cles.filter { it.id != c.id } + c); message = "🔐 « ${c.nom} » au coffre" }
    fun supprimerCle(c: Cle) { ecrireCoffre(cles.filter { it.id != c.id }); message = "Clé supprimée" }

    fun quitterApp() { finCache = System.currentTimeMillis() }
    fun revenirApp() {
        if (finCache > 0 && System.currentTimeMillis() - finCache > 60000) {
            if (verrouActif && pinDefini) verrouille = true
            fermerCoffre()
        }
        finCache = 0
    }

    var quarantaine by mutableStateOf(listOf<ElementQuarantaine>())
    fun chargerQuarantaine() { quarantaine = Securite.listeQuarantaine(ctx) }

    fun mettreEnQuarantaine(f: File, raison: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { Securite.mettreEnQuarantaine(ctx, f, raison) }
            message = if (ok) "☣️ « ${f.name} » mis en quarantaine" else "Impossible de déplacer ce fichier"
            alerte = null; lecteur = null; chargerQuarantaine(); actualiser()
        }
    }

    fun sortirDeQuarantaine(e: ElementQuarantaine) {
        viewModelScope.launch {
            val f = withContext(Dispatchers.IO) { Securite.sortirDeQuarantaine(ctx, e) }
            message = if (f != null) "Remis dans ${f.parentFile?.name}" else "Impossible"; chargerQuarantaine()
        }
    }

    fun detruireQuarantaine(e: ElementQuarantaine) { Securite.detruire(ctx, e); chargerQuarantaine(); message = "Fichier dangereux effacé" }

    // --- Dossier privé (fichiers chiffrés, invisibles hors de l'application) ---
    var prives by mutableStateOf(listOf<ElementPrive>())
    private val dossierPrive: File get() = File(ctx.filesDir, "prive").apply { mkdirs() }

    fun chargerPrives() {
        prives = try {
            val t = prefs.getString("prives", null)
            if (t == null) emptyList() else {
                val a = JSONArray(Crypto.dechiffrerTexte(t))
                (0 until a.length()).map { i -> val o = a.getJSONObject(i); ElementPrive(o.getString("id"), o.getString("nom"), o.getLong("taille"), o.getLong("date")) }
                    .filter { File(dossierPrive, it.id).exists() }
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun ecrirePrives(l: List<ElementPrive>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("nom", it.nom).put("taille", it.taille).put("date", it.date)) }
        prefs.edit().putString("prives", Crypto.chiffrerTexte(a.toString())).apply()
        prives = l
    }

    fun versPrive() {
        val l = selectionnes().filter { it.isFile }; if (l.isEmpty()) { message = "Choisis des fichiers (pas des dossiers)"; return }
        selection = emptySet()
        travail = viewModelScope.launch {
            chargerPrives()
            val total = l.sumOf { it.length() }.coerceAtLeast(1L); var fait = 0L
            val ajoutes = mutableListOf<ElementPrive>()
            withContext(Dispatchers.IO) {
                for (f in l) {
                    if (!isActive) break
                    val id = UUID.randomUUID().toString()
                    try {
                        Crypto.chiffrerFichier(f, File(dossierPrive, id)) { n -> fait += n; tache = Tache("Chiffrement", fait.toFloat() / total, f.name) }
                        ajoutes.add(ElementPrive(id, f.name, f.length(), System.currentTimeMillis()))
                        f.delete()
                    } catch (e: Exception) { File(dossierPrive, id).delete() }
                }
            }
            ecrirePrives(prives + ajoutes)
            tache = null; message = "🔒 ${ajoutes.size} fichier(s) chiffré(s) dans le dossier privé"; actualiser()
        }
    }

    fun ouvrirPrive(e: ElementPrive, ctxUi: Context) {
        viewModelScope.launch {
            val f = withContext(Dispatchers.IO) {
                val d = File(ctx.cacheDir, "ouvert").apply { mkdirs() }
                val f = File(d, e.nom); Crypto.dechiffrerFichier(File(dossierPrive, e.id), f); f
            }
            ouvrirSansControle(f, ctxUi)
        }
    }

    fun sortirPrive(e: ElementPrive) {
        viewModelScope.launch {
            val dest = withContext(Dispatchers.IO) {
                val d = File(Stockage.racine, Environment.DIRECTORY_DOWNLOADS + "/Lushi Privé").apply { mkdirs() }
                val f = Stockage.nomLibre(d, e.nom); Crypto.dechiffrerFichier(File(dossierPrive, e.id), f); File(dossierPrive, e.id).delete(); f
            }
            ecrirePrives(prives.filter { it.id != e.id }); message = "Sorti dans Download/Lushi Privé : ${dest.name}"
        }
    }

    fun effacerPrive(e: ElementPrive) { File(dossierPrive, e.id).delete(); ecrirePrives(prives.filter { it.id != e.id }); message = "Effacé du dossier privé" }

    fun nettoyerCache() { File(ctx.cacheDir, "ouvert").deleteRecursively() }

    // --- GitHub ---
    var depots by mutableStateOf(chargerDepots())
    var ghDepot by mutableStateOf<Depot?>(null)
    var ghChemin by mutableStateOf("")
    var ghListe by mutableStateOf(listOf<ElementGh>())
    var ghExecutions by mutableStateOf<List<Execution>?>(null)
    var ghChargement by mutableStateOf(false)
    var ghErreur by mutableStateOf<String?>(null)

    private fun chargerDepots(): List<Depot> = try {
        val a = JSONArray(prefs.getString("depots", "[]"))
        (0 until a.length()).map { i -> val o = a.getJSONObject(i); Depot(o.getString("id"), o.getString("nom"), o.getString("proprio"), o.getString("repo"), o.optString("branche", "main"), o.optString("cle")) }
    } catch (e: Exception) { emptyList() }

    fun enregistrerDepot(d: Depot) {
        depots = depots.filter { it.id != d.id } + d
        val a = JSONArray()
        depots.forEach { a.put(JSONObject().put("id", it.id).put("nom", it.nom).put("proprio", it.proprio).put("repo", it.repo).put("branche", it.branche).put("cle", it.cleId)) }
        prefs.edit().putString("depots", a.toString()).apply()
        message = "🐙 Dépôt « ${d.nom} » enregistré"
    }

    fun supprimerDepot(d: Depot) {
        depots = depots.filter { it.id != d.id }
        val a = JSONArray()
        depots.forEach { a.put(JSONObject().put("id", it.id).put("nom", it.nom).put("proprio", it.proprio).put("repo", it.repo).put("branche", it.branche).put("cle", it.cleId)) }
        prefs.edit().putString("depots", a.toString()).apply()
    }

    fun jeton(d: Depot): String? = if (!coffreOuvert) null else cles.firstOrNull { it.id == d.cleId }?.valeur

    fun ghOuvrir(d: Depot, chemin: String) {
        val j = jeton(d) ?: run { ghErreur = "Ouvre d'abord le coffre (la clé de ce dépôt y est gardée)"; return }
        ghDepot = d; ghChemin = chemin; ghChargement = true; ghErreur = null; ghExecutions = null
        viewModelScope.launch {
            try { ghListe = withContext(Dispatchers.IO) { GitHub.lister(d, j, chemin) } }
            catch (e: Exception) { ghListe = emptyList(); ghErreur = if (e is java.net.UnknownHostException) "Pas de connexion Internet" else e.message }
            ghChargement = false
        }
    }

    fun ghRamener(e: ElementGh) {
        val d = ghDepot ?: return; val j = jeton(d) ?: return
        val destDossier = ongletCourant.dossier
        viewModelScope.launch {
            tache = Tache("Téléchargement depuis GitHub", -1f, e.nom)
            val r = withContext(Dispatchers.IO) {
                try {
                    val dest = Stockage.nomLibre(destDossier, e.nom)
                    val code = GitHub.telecharger("/repos/${d.proprio}/${d.repo}/contents/${GitHub.enc(e.chemin)}?ref=${URLEncoder.encode(d.branche, "UTF-8")}", j, dest)
                    if (code in 200..299) "⬇ « ${dest.name} » ramené dans ${destDossier.name}" else { dest.delete(); GitHub.message(code, "") }
                } catch (x: Exception) { "Pas de connexion Internet" }
            }
            tache = null; message = r; actualiser()
        }
    }

    fun ghEnvoyer(d: Depot, dossierDistant: String, fichiers: List<File>) {
        val j = jeton(d) ?: run { message = "Ouvre d'abord le coffre"; return }
        val l = fichiers.filter { it.isFile }
        selection = emptySet()
        travail = viewModelScope.launch {
            var ok = 0; val erreurs = mutableListOf<String>()
            l.forEachIndexed { i, f ->
                tache = Tache("Envoi sur GitHub", i.toFloat() / l.size, f.name)
                try { withContext(Dispatchers.IO) { GitHub.envoyer(d, j, (dossierDistant.trim('/') + "/" + f.name).trim('/'), f) }; ok++ }
                catch (e: Exception) { erreurs.add(f.name + " : " + (if (e is java.net.UnknownHostException) "pas d'Internet" else e.message)) }
            }
            tache = null
            message = "🐙 $ok fichier(s) envoyé(s) dans « ${d.nom} »" + if (erreurs.isNotEmpty()) " · problème : " + erreurs.joinToString(" ; ") else ""
        }
    }

    fun ghFabrications(d: Depot) {
        val j = jeton(d) ?: run { ghErreur = "Ouvre d'abord le coffre"; return }
        ghDepot = d; ghChargement = true; ghErreur = null
        viewModelScope.launch {
            try { ghExecutions = withContext(Dispatchers.IO) { GitHub.executions(d, j) } }
            catch (e: Exception) { ghErreur = if (e is java.net.UnknownHostException) "Pas de connexion Internet" else e.message }
            ghChargement = false
        }
    }

    // --- Partage Wi-Fi ---
    private var serveur: ServeurWifi? = null
    var wifiAdresse by mutableStateOf<String?>(null)
    var wifiDossier by mutableStateOf<File?>(null)

    fun demarrerWifi(d: File) {
        arreterWifi()
        val ip = ServeurWifi.adresseIp() ?: run { message = "Pas de Wi-Fi : connecte les deux appareils au même Wi-Fi (ou au point d'accès de l'un d'eux)"; return }
        try {
            val s = ServeurWifi(d) { nom -> message = "📶 Reçu : $nom"; if (d.absolutePath == dossier.absolutePath) actualiser() }
            s.demarrer(8080); serveur = s; wifiAdresse = "http://$ip:8080"; wifiDossier = d
        } catch (e: Exception) { message = "Impossible de démarrer le partage : ${e.message}" }
    }

    fun arreterWifi() { serveur?.arreter(); serveur = null; wifiAdresse = null }
    override fun onCleared() { arreterWifi(); super.onCleared() }

    // --- Tableau de bord ---
    var bilan by mutableStateOf<Bilan?>(null)
    var bilanProgres by mutableStateOf<String?>(null)
    private var bilanJob: Job? = null

    fun analyserTelephone() {
        bilanJob?.cancel()
        bilanProgres = "Analyse de la mémoire…"
        bilanJob = viewModelScope.launch {
            val b = withContext(Dispatchers.IO) {
                Analyse.bilan(Stockage.racine, { n -> bilanProgres = if (n >= 0) "$n fichiers analysés…" else "Recherche des doublons… ${-n}" }, { isActive })
            }
            bilan = b; bilanProgres = null
        }
    }
}

// ============================================================================
// 4. INTERFACE
// ============================================================================
class MainActivity : ComponentActivity() {
    private val vm: ExplorerVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.parseColor("#0B3B46")
        setContent { LushiTheme(vm.theme) { Racine(vm, demanderAcces = { demanderAcces() }) } }
    }

    override fun onResume() { super.onResume(); vm.revenirApp(); vm.verifierAcces() }
    override fun onPause() { super.onPause(); vm.quitterApp() }
    override fun onDestroy() { super.onDestroy(); if (isFinishing) vm.nettoyerCache() }

    private fun demanderAcces() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try { startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))) }
            catch (e: Exception) { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        } else requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 7)
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        vm.verifierAcces()
    }
}

// Empreinte digitale (Android 9 et plus), sans bibliothèque supplémentaire
fun empreinte(ctx: Context, ok: () -> Unit) {
    val act = ctx as? Activity ?: return
    if (Build.VERSION.SDK_INT < 28) { Toast.makeText(ctx, "Empreinte non disponible sur ce téléphone : utilise le PIN", Toast.LENGTH_LONG).show(); return }
    try {
        val ex = act.mainExecutor
        val bp = android.hardware.biometrics.BiometricPrompt.Builder(act)
            .setTitle("Lushi Explorer").setSubtitle("Pose ton doigt pour déverrouiller")
            .setNegativeButton("Utiliser le PIN", ex) { _, _ -> }.build()
        bp.authenticate(CancellationSignal(), ex, object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) { ok() }
        })
    } catch (e: Exception) { Toast.makeText(ctx, "Empreinte indisponible : utilise le PIN", Toast.LENGTH_LONG).show() }
}

@Composable
fun Racine(vm: ExplorerVM, demanderAcces: () -> Unit) {
    if (!vm.acces) { EcranAcces(demanderAcces); return }
    if (vm.verrouille) { EcranVerrou(vm, "Lushi Explorer est verrouillé") { vm.deverrouiller() }; return }
    Explorateur(vm)
}

@Composable
fun Explorateur(vm: ExplorerVM) {
    val ctx = LocalContext.current
    val large = LocalConfiguration.current.screenWidthDp >= 840
    val tiroir = rememberDrawerState(DrawerValue.Closed)
    val portee = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var dialogue by remember { mutableStateOf<String?>(null) }
    var proprietes by remember { mutableStateOf<Element?>(null) }

    LaunchedEffect(vm.message) { vm.message?.let { snack.showSnackbar(it, withDismissAction = true); vm.message = null } }

    BackHandler(enabled = true) {
        when {
            tiroir.isOpen -> portee.launch { tiroir.close() }
            vm.editeur != null -> vm.editeur = null
            vm.lecteur != null -> vm.lecteur = null
            vm.ecran != Ecran.EXPLORER -> vm.ecran = Ecran.EXPLORER
            vm.selection.isNotEmpty() -> vm.aucun()
            vm.resultats != null -> vm.finRecherche()
            !vm.reculer() -> (ctx as? Activity)?.moveTaskToBack(true)
        }
    }

    val navigation: @Composable () -> Unit = {
        VoletNavigation(vm,
            aller = { f -> vm.ouvrirDossier(f); portee.launch { tiroir.close() } },
            ecran = { e -> vm.ecran = e; portee.launch { tiroir.close() } })
    }

    val contenu: @Composable () -> Unit = {
        Scaffold(snackbarHost = { SnackbarHost(snack) }, containerColor = MaterialTheme.colorScheme.background) { marges ->
            Column(Modifier.padding(marges).fillMaxSize()) {
                BarreTitre(vm, large, ouvrirTiroir = { portee.launch { tiroir.open() } })
                if (vm.ecran == Ecran.EXPLORER) {
                    if (vm.onglets.size > 1) BarreOnglets(vm)
                    BarreAdresse(vm)
                    BarreCommandes(vm, ctx, demander = { dialogue = it }, proprietes = { proprietes = it })
                    Box(Modifier.weight(1f).fillMaxWidth()) { ZoneContenu(vm, ctx, proprietes = { proprietes = it }) }
                    BarreEtat(vm)
                } else Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (vm.ecran) {
                        Ecran.ACCUEIL -> EcranAccueil(vm, ctx)
                        Ecran.COFFRE -> EcranCoffre(vm, ctx)
                        Ecran.PRIVE -> EcranPrive(vm, ctx)
                        Ecran.QUARANTAINE -> EcranQuarantaine(vm)
                        Ecran.GITHUB -> EcranGitHub(vm, ctx)
                        Ecran.WIFI -> EcranWifi(vm)
                        Ecran.ATELIER -> EcranAtelier(vm, ctx, demander = { dialogue = it })
                        Ecran.REGLAGES -> EcranReglages(vm)
                        Ecran.EXPLORER -> {}
                    }
                }
            }
        }
    }

    if (large) {
        Row(Modifier.fillMaxSize()) {
            Surface(Modifier.width(280.dp).fillMaxHeight(), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) { navigation() }
            Box(Modifier.weight(1f)) { contenu() }
        }
    } else {
        ModalNavigationDrawer(drawerState = tiroir, drawerContent = { ModalDrawerSheet(Modifier.width(300.dp)) { navigation() } }) { contenu() }
    }

    // --- Fenêtres de dialogue ---
    when (dialogue) {
        "nouveau" -> DialogueTexte("Nouveau dossier", "", "Créer", onFin = { dialogue = null }) { vm.nouveauDossier(it) }
        "fichier" -> DialogueTexte("Nouveau fichier texte", "nouveau.txt", "Créer", onFin = { dialogue = null }) { vm.nouveauFichier(it) }
        "collerFichier" -> {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val texte = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() ?: ""
            if (texte.isEmpty()) { vm.message = "Le presse-papiers est vide"; dialogue = null }
            else DialogueTexte("Coller comme fichier (${texte.length} caractères)", "index.html", "Créer le fichier", onFin = { dialogue = null }) { vm.nouveauFichier(it, texte) }
        }
        "renommer" -> {
            val l = vm.selectionnes()
            if (l.isEmpty()) dialogue = null
            else if (l.size == 1) DialogueTexte("Renommer", l[0].name, "Renommer", onFin = { dialogue = null }) { vm.renommer(l[0], it) }
            else DialogueTexte("Renommer ${l.size} éléments (Nom (1), Nom (2)…)", "Photo", "Renommer tout", onFin = { dialogue = null }) { vm.renommerEnLot(it) }
        }
        "supprimer" -> Confirmation(
            if (vm.dansCorbeille) "Effacer pour toujours ?" else "Mettre à la corbeille ?",
            if (vm.dansCorbeille) "${vm.selection.size} élément(s) seront effacés définitivement." else "${vm.selection.size} élément(s) iront dans la corbeille Lushi. Tu pourras les remettre en place, ou appuyer sur ↶.",
            if (vm.dansCorbeille) "Effacer" else "Supprimer", onFin = { dialogue = null }) { vm.supprimer() }
        "vider" -> Confirmation("Vider la corbeille ?", "Tout ce qui est dans la corbeille Lushi sera effacé définitivement.", "Vider", onFin = { dialogue = null }) { vm.viderCorbeille() }
        "prive" -> Confirmation("Mettre dans le dossier privé ?", "Les fichiers seront chiffrés et rangés dans Lushi Explorer. Les originaux seront effacés du téléphone : seuls toi et ton PIN pourrez les revoir.", "Chiffrer", onFin = { dialogue = null }) { vm.versPrive() }
        "github" -> DialogueGitHub(vm, onFin = { dialogue = null })
    }

    vm.conflit?.let { c ->
        AlertDialog(
            onDismissRequest = { vm.conflit = null },
            title = { Text("Ces fichiers existent déjà ici") },
            text = { Text(c.noms.take(5).joinToString("\n") { "• $it" } + (if (c.noms.size > 5) "\n… et ${c.noms.size - 5} autre(s)" else "") + "\n\nQue veux-tu faire ?") },
            confirmButton = {
                Column {
                    TextButton(onClick = { vm.executerCollage(c.pp, "remplacer") }) { Text("Remplacer (l'ancien va à la corbeille)") }
                    TextButton(onClick = { vm.executerCollage(c.pp, "deux") }) { Text("Garder les deux") }
                    TextButton(onClick = { vm.executerCollage(c.pp, "ignorer") }) { Text("Ignorer ces fichiers") }
                }
            },
            dismissButton = { TextButton(onClick = { vm.conflit = null }) { Text("Annuler") } }
        )
    }

    vm.alerte?.let { (f, v) ->
        AlertDialog(
            onDismissRequest = { vm.alerte = null },
            title = { Text("☣️ Fichier dangereux") },
            text = { Text("« ${f.name} »\n\n" + v.raisons.joinToString("\n") { "• $it" } + "\n\nConseil : mets-le en quarantaine.") },
            confirmButton = { TextButton(onClick = { vm.mettreEnQuarantaine(f, v.raisons.first()) }) { Text("Mettre en quarantaine") } },
            dismissButton = { TextButton(onClick = { vm.alerte = null; vm.ouvrirSansControle(f, ctx) }) { Text("Ouvrir quand même", color = MaterialTheme.colorScheme.error) } }
        )
    }

    proprietes?.let { e -> FeuilleProprietes(e, vm, ctx, fermer = { proprietes = null }, renommer = { proprietes = null; vm.selection = setOf(e.chemin); dialogue = "renommer" }) }

    vm.lecteur?.let { f -> Lecteur(vm, f, ctx) }
    vm.editeur?.let { f -> Editeur(vm, f, ctx) }
}

@Composable
fun Confirmation(titre: String, texte: String, bouton: String, onFin: () -> Unit, valider: () -> Unit) {
    AlertDialog(
        onDismissRequest = onFin, title = { Text(titre) }, text = { Text(texte) },
        confirmButton = { TextButton(onClick = { onFin(); valider() }) { Text(bouton, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onFin) { Text("Annuler") } }
    )
}

@Composable
fun EcranAcces(demander: () -> Unit) {
    Box(Modifier.fillMaxSize().background(LushiNuit).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Logo(72); Spacer(Modifier.height(18.dp))
            Text("Lushi Explorer", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("LushiPratique · la technologie au service de la cité", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            Spacer(Modifier.height(28.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(18.dp)) {
                    Text("🔓 Autoriser l'accès aux fichiers", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF0F172A))
                    Spacer(Modifier.height(8.dp))
                    Text("Comme l'Explorateur de Windows, Lushi Explorer gère tous les fichiers du téléphone : Download, WhatsApp, photos, documents… Android demande ton accord une seule fois.\n\nAppuie sur le bouton, active l'interrupteur à côté de Lushi Explorer, puis reviens ici.", fontSize = 14.sp, color = Color(0xFF334155), lineHeight = 20.sp)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = demander, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = LushiAmbre, contentColor = Color(0xFF1F1300))) { Text("Autoriser l'accès", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun EcranVerrou(vm: ExplorerVM, titre: String, ouvrir: () -> Unit) {
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var erreur by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { empreinte(ctx) { ouvrir() } }
    Box(Modifier.fillMaxSize().background(LushiNuit).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 420.dp)) {
            Logo(64); Spacer(Modifier.height(14.dp))
            Text("🔒 $titre", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            ChampPin(pin, { pin = it; erreur = "" }, "Code PIN", clair = true)
            if (erreur.isNotEmpty()) Text(erreur, color = Color(0xFFFCA5A5), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(14.dp))
            Button(onClick = { if (vm.verifierPin(pin)) ouvrir() else { erreur = vm.message ?: "PIN incorrect"; vm.message = null; pin = "" } },
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = LushiAmbre, contentColor = Color(0xFF1F1300))) { Text("Ouvrir", fontWeight = FontWeight.Bold) }
            TextButton(onClick = { empreinte(ctx) { ouvrir() } }) { Text("👆 Utiliser l'empreinte", color = Color.White) }
        }
    }
}

@Composable
fun ChampPin(valeur: String, change: (String) -> Unit, libelle: String, clair: Boolean = false) {
    OutlinedTextField(
        value = valeur, onValueChange = { v -> change(v.filter { it.isDigit() }.take(8)) },
        label = { Text(libelle, color = if (clair) Color.White.copy(alpha = 0.8f) else Color.Unspecified) },
        singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        textStyle = TextStyle(fontSize = 22.sp, letterSpacing = 8.sp, color = if (clair) Color.White else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun Logo(taille: Int) {
    Box(Modifier.size(taille.dp).clip(RoundedCornerShape((taille / 4).dp)).background(LushiAmbre), contentAlignment = Alignment.Center) {
        Text("LE", fontSize = (taille / 2.6).sp, fontWeight = FontWeight.Black, color = LushiNuit)
    }
}

@Composable
fun BarreTitre(vm: ExplorerVM, large: Boolean, ouvrirTiroir: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(LushiNuit).padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!large) BoutonTexte("☰", Color.White) { ouvrirTiroir() }
        Spacer(Modifier.width(4.dp)); Logo(30); Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Lushi Explorer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(
                if (vm.ecran != Ecran.EXPLORER) vm.ecran.icone + " " + vm.ecran.titre else if (vm.dansCorbeille) "Corbeille" else vm.dossier.name.ifEmpty { "Ce téléphone" },
                color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (vm.ecran != Ecran.EXPLORER) BoutonTexte("📁", Color.White) { vm.ecran = Ecran.EXPLORER }
        else {
            if (vm.dernierAnnulable != null) BoutonTexte("↶", Color.White) { vm.annuler() }
            BoutonTexte("⊕", Color.White) { vm.nouvelOnglet() }
            BoutonTexte("⟳", Color.White) { vm.actualiser() }
        }
    }
}

@Composable
fun BarreOnglets(vm: ExplorerVM) {
    LazyRow(Modifier.fillMaxWidth().background(LushiNuit.copy(alpha = 0.92f)).padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(vm.onglets) { i, o ->
            val actif = i == vm.actif
            Row(
                Modifier.clip(RoundedCornerShape(10.dp)).background(if (actif) MaterialTheme.colorScheme.surface else Color.White.copy(alpha = 0.12f))
                    .clickable { vm.changerOnglet(i) }.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📁 " + o.dossier.name.ifEmpty { "Ce téléphone" }, fontSize = 13.sp, maxLines = 1, color = if (actif) MaterialTheme.colorScheme.onSurface else Color.White, modifier = Modifier.widthIn(max = 150.dp), overflow = TextOverflow.Ellipsis)
                Text("✕", fontSize = 13.sp, color = if (actif) MaterialTheme.colorScheme.onSurfaceVariant else Color.White, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.fermerOnglet(i) }.padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
fun BoutonTexte(t: String, couleur: Color = MaterialTheme.colorScheme.onSurface, actif: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).clickable(enabled = actif) { onClick() }, contentAlignment = Alignment.Center) {
        Text(t, fontSize = 20.sp, color = if (actif) couleur else couleur.copy(alpha = 0.3f))
    }
}

@Composable
fun BarreAdresse(vm: ExplorerVM) {
    val racine = vm.racineActuelle()
    val vol = vm.volumes.firstOrNull { it.racine.absolutePath == racine.absolutePath }
    val rel = vm.dossier.absolutePath.removePrefix(racine.absolutePath).trim('/')
    val morceaux = if (rel.isEmpty()) emptyList() else rel.split('/')
    val etatListe = rememberLazyListState()
    LaunchedEffect(vm.dossier) { if (morceaux.isNotEmpty()) etatListe.scrollToItem(morceaux.size) }
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BoutonTexte("←", actif = vm.peutReculer) { vm.reculer() }
                BoutonTexte("→", actif = vm.peutAvancer) { vm.avancer() }
                BoutonTexte("↑", actif = rel.isNotEmpty()) { vm.monter() }
                LazyRow(state = etatListe, modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.background).padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    item { Miette((vol?.icone ?: "📱") + " " + (if (vol == null || vol.racine.absolutePath == Stockage.racine.absolutePath) "Ce téléphone" else vol.nom), morceaux.isEmpty()) { vm.ouvrirDossier(racine) } }
                    items(morceaux.size) { i ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 2.dp))
                            val cible = File(racine.absolutePath + "/" + morceaux.subList(0, i + 1).joinToString("/"))
                            Miette(if (morceaux[i] == ".LushiCorbeille") "🗑️ Corbeille" else morceaux[i], i == morceaux.size - 1) { vm.ouvrirDossier(cible) }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                OutlinedTextField(
                    value = vm.filtre, onValueChange = { vm.filtre = it; if (vm.resultats != null) vm.resultats = null },
                    placeholder = { Text("🔎 Rechercher dans ${vm.dossier.name.ifEmpty { "Ce téléphone" }}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)
                )
                if (vm.filtre.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    if (vm.resultats == null) TextButton(onClick = { vm.chercherPartout() }) { Text("Partout") } else TextButton(onClick = { vm.finRecherche() }) { Text("✕") }
                }
            }
        }
    }
}

@Composable
fun Miette(t: String, actuel: Boolean, onClick: () -> Unit) {
    Text(t, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onClick() }.padding(horizontal = 8.dp, vertical = 8.dp),
        fontWeight = if (actuel) FontWeight.Bold else FontWeight.Medium, color = if (actuel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary, fontSize = 14.sp, maxLines = 1)
}

@Composable
fun BarreCommandes(vm: ExplorerVM, ctx: Context, demander: (String) -> Unit, proprietes: (Element) -> Unit) {
    val n = vm.selection.size
    val sel = vm.selectionnes()
    var menuNouveau by remember { mutableStateOf(false) }
    var menuTri by remember { mutableStateOf(false) }
    var menuVue by remember { mutableStateOf(false) }
    var menuPlus by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (vm.dansCorbeille) {
                Commande("♻️", "Restaurer", n > 0) { vm.restaurerSelection() }
                Commande("🗑️", "Effacer", n > 0) { demander("supprimer") }
                Commande("🧹", "Vider", vm.elements.isNotEmpty()) { demander("vider") }
            } else {
                Box {
                    Commande("📁", "Nouveau", true) { menuNouveau = true }
                    DropdownMenu(expanded = menuNouveau, onDismissRequest = { menuNouveau = false }) {
                        DropdownMenuItem(text = { Text("📁  Dossier") }, onClick = { menuNouveau = false; demander("nouveau") })
                        DropdownMenuItem(text = { Text("📝  Fichier texte") }, onClick = { menuNouveau = false; demander("fichier") })
                        if (vm.modeDev) DropdownMenuItem(text = { Text("📋  Coller comme fichier") }, onClick = { menuNouveau = false; demander("collerFichier") })
                    }
                }
                Commande("✂️", "Couper", n > 0) { vm.copier(true) }
                Commande("📋", "Copier", n > 0) { vm.copier(false) }
                Commande("📥", "Coller" + (vm.pressePapiers?.let { " (${it.fichiers.size})" } ?: ""), vm.pressePapiers != null) { vm.coller() }
                Commande("✏️", "Renommer", n > 0) { demander("renommer") }
                Commande("📤", "Partager", n > 0 && sel.all { it.isFile }) { partager(ctx, sel) }
                Commande("🗑️", "Supprimer", n > 0) { demander("supprimer") }
                Commande("ℹ️", "Propriétés", n == 1) { sel.firstOrNull()?.let { proprietes(Stockage.versElement(it)) } }
                Box {
                    Commande("⋯", "Plus", true) { menuPlus = true }
                    DropdownMenu(expanded = menuPlus, onDismissRequest = { menuPlus = false }) {
                        DropdownMenuItem(text = { Text("🗜️  Compresser en ZIP") }, enabled = n > 0, onClick = { menuPlus = false; vm.compresser() })
                        DropdownMenuItem(text = { Text("📦  Extraire le ZIP") }, enabled = n == 1 && sel[0].extension.lowercase(Locale.ROOT) == "zip", onClick = { menuPlus = false; vm.extraire(sel[0]) })
                        DropdownMenuItem(text = { Text("🔒  Mettre dans le dossier privé") }, enabled = n > 0, onClick = { menuPlus = false; demander("prive") })
                        if (vm.modeDev) DropdownMenuItem(text = { Text("🐙  Envoyer sur GitHub") }, enabled = n > 0 && sel.all { it.isFile }, onClick = { menuPlus = false; demander("github") })
                        DropdownMenuItem(text = { Text("📑  Ouvrir dans un nouvel onglet") }, enabled = n == 1 && sel[0].isDirectory, onClick = { menuPlus = false; vm.nouvelOnglet(sel[0]) })
                        DropdownMenuItem(text = { Text("📌  Épingler / désépingler ce dossier") }, onClick = { menuPlus = false; vm.epingler(if (n == 1 && sel[0].isDirectory) sel[0] else vm.dossier) })
                    }
                }
            }
            Box {
                Commande("⇅", "Trier", true) { menuTri = true }
                DropdownMenu(expanded = menuTri, onDismissRequest = { menuTri = false }) {
                    Tri.values().forEach { t -> DropdownMenuItem(text = { Text((if (vm.tri == t) (if (vm.triInverse) "▲ " else "▼ ") else "    ") + t.libelle) }, onClick = { vm.changerTri(t); menuTri = false }) }
                }
            }
            Box {
                Commande(vm.vue.icone, "Affichage", true) { menuVue = true }
                DropdownMenu(expanded = menuVue, onDismissRequest = { menuVue = false }) {
                    Vue.values().forEach { v -> DropdownMenuItem(text = { Text((if (vm.vue == v) "✓ " else "    ") + v.icone + "  " + v.libelle) }, onClick = { vm.changerVue(v); menuVue = false }) }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text((if (vm.caches) "✓ " else "    ") + "Afficher les fichiers cachés") }, onClick = { vm.basculerCaches(); menuVue = false })
                }
            }
            val tous = vm.visibles().size
            Commande("☑️", if (n > 0 && n == tous) "Aucun" else "Tout", tous > 0) { if (n > 0 && n == tous) vm.aucun() else vm.toutSelectionner() }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

@Composable
fun Commande(icone: String, libelle: String, actif: Boolean, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = actif) { onClick() }.alpha(if (actif) 1f else 0.35f).padding(horizontal = 9.dp, vertical = 5.dp).widthIn(min = 52.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icone, fontSize = 19.sp)
        Text(libelle, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun ZoneContenu(vm: ExplorerVM, ctx: Context, proprietes: (Element) -> Unit) {
    val liste = vm.visibles()
    val clic: (Element) -> Unit = { e ->
        if (vm.selection.isNotEmpty()) vm.basculer(e)
        else if (e.dossier) vm.ouvrirDossier(e.fichier)
        else if (vm.dansCorbeille) proprietes(e)
        else vm.ouvrir(e.fichier, ctx)
    }
    val long: (Element) -> Unit = { e -> vm.basculer(e) }
    if (vm.chargement && liste.isEmpty()) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return }
    if (liste.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(if (vm.dansCorbeille) "🗑️" else if (vm.filtre.isNotBlank()) "🔎" else "📂", fontSize = 52.sp)
            Spacer(Modifier.height(10.dp))
            Text(when { vm.dansCorbeille -> "La corbeille est vide."; vm.filtre.isNotBlank() -> "Aucun résultat ici.\nAppuie sur « Partout » pour chercher dans tous les sous-dossiers."; else -> "Ce dossier est vide." },
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val ti = vm.tailleIcones
    when (vm.vue) {
        Vue.GRILLE -> LazyVerticalGrid(columns = GridCells.Adaptive((ti + 48).dp), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            items(liste, key = { it.chemin }) { e -> Tuile(e, ti, e.chemin in vm.selection, vm.resultats != null, { clic(e) }, { long(e) }) }
        }
        Vue.LISTE -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp)) {
            items(liste, key = { it.chemin }) { e -> Ligne(e, e.chemin in vm.selection, vm.resultats != null, false, { clic(e) }, { long(e) }) }
        }
        Vue.DETAILS -> Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 8.dp)) {
                EnTete("Nom", Tri.NOM, vm, Modifier.weight(1f)); EnTete("Modifié", Tri.DATE, vm, Modifier.width(96.dp)); EnTete("Taille", Tri.TAILLE, vm, Modifier.width(72.dp))
            }
            LazyColumn(Modifier.fillMaxSize()) { items(liste, key = { it.chemin }) { e -> Ligne(e, e.chemin in vm.selection, vm.resultats != null, true, { clic(e) }, { long(e) }) } }
        }
    }
}

@Composable
fun EnTete(t: String, tri: Tri, vm: ExplorerVM, m: Modifier) {
    Text(t + if (vm.tri == tri) (if (vm.triInverse) " ▲" else " ▼") else "", modifier = m.clickable { vm.changerTri(tri) }, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Icone(e: Element, taille: Int) {
    val cat = Categorie.de(e.ext)
    if (!e.dossier && (cat == Categorie.IMAGE || cat == Categorie.VIDEO)) {
        val image by produceState<ImageBitmap?>(null, e.chemin) { value = withContext(Dispatchers.IO) { Miniatures.charger(e.fichier, cat)?.asImageBitmap() } }
        val img = image
        if (img != null) {
            Box(Modifier.size(taille.dp).clip(RoundedCornerShape((taille / 5).dp))) {
                Image(img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (cat == Categorie.VIDEO) Text("▶", color = Color.White, fontSize = (taille / 3).sp, modifier = Modifier.align(Alignment.Center))
            }
            return
        }
    }
    Box(Modifier.size(taille.dp).clip(RoundedCornerShape((taille / 5).dp)).background(if (e.dossier) LushiAmbre else cat.couleur), contentAlignment = Alignment.Center) {
        if (e.dossier) Text("📁", fontSize = (taille / 2).sp)
        else Text(e.ext.take(4).uppercase(Locale.ROOT).ifEmpty { cat.icone }, color = Color.White, fontWeight = FontWeight.Black, fontSize = (taille / 4.2).sp, maxLines = 1)
    }
}

@Composable
fun Tuile(e: Element, ti: Int, choisi: Boolean, lieu: Boolean, clic: () -> Unit, long: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (choisi) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)
            .border(if (choisi) 2.dp else 1.dp, if (choisi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
            .combinedClickable(onClick = clic, onLongClick = long).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Icone(e, ti)
            if (choisi) Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 5.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(nomAffiche(e), fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 15.sp)
        Text(if (e.dossier) "${e.nbEnfants} élément(s)" else taille(e.taille), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        if (lieu) Text(e.fichier.parentFile?.name ?: "", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Ligne(e: Element, choisi: Boolean, lieu: Boolean, details: Boolean, clic: () -> Unit, long: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = if (details) 0.dp else 3.dp).clip(RoundedCornerShape(if (details) 0.dp else 12.dp))
            .background(if (choisi) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else if (details) Color.Transparent else MaterialTheme.colorScheme.surface)
            .combinedClickable(onClick = clic, onLongClick = long).padding(horizontal = 10.dp, vertical = if (details) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (details) Text(if (choisi) "☑" else "☐", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 6.dp))
        Icone(e, if (details) 30 else 42)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(nomAffiche(e), fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!details || lieu) Text(
                (if (lieu) "📁 " + (e.fichier.parentFile?.name ?: "") + " · " else "") + if (!details) (if (e.dossier) "${e.nbEnfants} élément(s)" else taille(e.taille) + " · " + Categorie.de(e.ext).libelle) + " · " + date(e.modifie) else "",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (details) {
            Text(dateCourte(e.modifie), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(96.dp))
            Text(if (e.dossier) "—" else taille(e.taille), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(72.dp), textAlign = TextAlign.End)
        } else if (choisi) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
fun BarreEtat(vm: ExplorerVM) {
    val t = vm.tache
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(Modifier.fillMaxWidth()) {
            if (t != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.titre + if (t.progression >= 0f) " · ${(t.progression * 100).toInt()} %" else "…", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        if (t.progression >= 0f) LinearProgressIndicator(progress = { t.progression.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                        else LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                        if (t.detail.isNotEmpty()) Text(t.detail, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.annulerTache() }) { Text("Arrêter") }
                }
            }
            val l = vm.visibles()
            val choisis = l.filter { it.chemin in vm.selection }
            val (libre, total) = vm.espace
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${l.size} élément(s)" + if (choisis.isNotEmpty()) " · ${choisis.size} sélectionné(s) · ${taille(choisis.sumOf { it.taille })}" else "", fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (vm.pressePapiers != null) Text("📋 ${vm.pressePapiers?.fichiers?.size} ", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                if (total > 0) Text("💽 ${taille(libre)} libres", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun VoletNavigation(vm: ExplorerVM, aller: (File) -> Unit, ecran: (Ecran) -> Unit) {
    val (libre, total) = vm.espace
    val ici = if (vm.ecran == Ecran.EXPLORER) vm.dossier.absolutePath else ""
    Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo(40); Spacer(Modifier.width(10.dp))
            Column { Text("Lushi Explorer", fontWeight = FontWeight.Bold, fontSize = 17.sp); Text("LushiPratique", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        EntreeNav("🏠", "Tableau de bord", vm.ecran == Ecran.ACCUEIL) { ecran(Ecran.ACCUEIL) }
        Titre("Accès rapide")
        vm.epingles.map { File(it) }.filter { it.exists() }.forEach { f -> EntreeNav("📌", f.name, f.absolutePath == ici) { aller(f) } }
        vm.raccourcis().forEach { r -> EntreeNav(r.icone, r.nom, r.dossier.absolutePath == ici) { aller(r.dossier) } }
        Titre("Ce téléphone")
        vm.volumes.forEach { v -> EntreeNav(v.icone, v.nom, v.racine.absolutePath == ici) { aller(v.racine) } }
        if (total > 0) Column(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
            LinearProgressIndicator(progress = { ((total - libre).toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = if (libre < total / 10) LushiRouge else LushiBleu)
            Text("${taille(libre)} libres sur ${taille(total)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        Titre("Sécurité")
        EntreeNav("🔐", "Coffre à clés", vm.ecran == Ecran.COFFRE) { ecran(Ecran.COFFRE) }
        EntreeNav("🔒", "Dossier privé", vm.ecran == Ecran.PRIVE) { ecran(Ecran.PRIVE) }
        EntreeNav("☣️", "Quarantaine", vm.ecran == Ecran.QUARANTAINE) { ecran(Ecran.QUARANTAINE) }
        EntreeNav("🗑️", "Corbeille", ici == Stockage.corbeille.absolutePath) { Stockage.corbeille.mkdirs(); aller(Stockage.corbeille) }
        Titre("Transferts")
        EntreeNav("📶", "Partage Wi-Fi", vm.ecran == Ecran.WIFI) { ecran(Ecran.WIFI) }
        if (vm.modeDev) {
            EntreeNav("🐙", "GitHub", vm.ecran == Ecran.GITHUB) { ecran(Ecran.GITHUB) }
            Titre("Développeur")
            EntreeNav("🛠️", "Atelier", vm.ecran == Ecran.ATELIER) { ecran(Ecran.ATELIER) }
        }
        Titre("Lushi")
        EntreeNav("⚙️", "Réglages", vm.ecran == Ecran.REGLAGES) { ecran(Ecran.REGLAGES) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun Titre(t: String) { Text(t.uppercase(Locale.FRANCE), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 18.dp, top = 16.dp, bottom = 4.dp)) }

@Composable
fun EntreeNav(icone: String, nom: String, actif: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 1.dp).clip(RoundedCornerShape(10.dp)).background(if (actif) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
        .clickable { onClick() }.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(icone, fontSize = 18.sp); Spacer(Modifier.width(12.dp))
        Text(nom, fontSize = 15.sp, fontWeight = if (actif) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun DialogueTexte(titre: String, depart: String, bouton: String, onFin: () -> Unit, valider: (String) -> Unit) {
    var texte by remember { mutableStateOf(depart) }
    AlertDialog(onDismissRequest = onFin, title = { Text(titre) },
        text = { OutlinedTextField(value = texte, onValueChange = { texte = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onFin(); valider(texte) }) { Text(bouton) } },
        dismissButton = { TextButton(onClick = onFin) { Text("Annuler") } })
}

@Composable
fun DialogueGitHub(vm: ExplorerVM, onFin: () -> Unit) {
    var choix by remember { mutableStateOf(vm.depots.firstOrNull()) }
    var chemin by remember { mutableStateOf("") }
    val fichiers = vm.selectionnes().filter { it.isFile }
    AlertDialog(onDismissRequest = onFin, title = { Text("🐙 Envoyer ${fichiers.size} fichier(s) sur GitHub") },
        text = {
            Column {
                if (vm.depots.isEmpty()) Text("Ajoute d'abord un dépôt dans 🐙 GitHub (volet de gauche).")
                vm.depots.forEach { d ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { choix = d }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (choix?.id == d.id) "◉ " else "○ ", color = MaterialTheme.colorScheme.primary); Text(d.nom + "  (" + d.repo + ")")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = chemin, onValueChange = { chemin = it }, label = { Text("Dossier dans le dépôt (vide = racine)") }, singleLine = true)
                if (!vm.coffreOuvert) Text("Le coffre est fermé : ouvre-le dans 🔐 Coffre à clés, la clé GitHub y est gardée.", color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(enabled = choix != null && vm.coffreOuvert, onClick = { onFin(); choix?.let { vm.ghEnvoyer(it, chemin, fichiers) } }) { Text("Envoyer") } },
        dismissButton = { TextButton(onClick = onFin) { Text("Annuler") } })
}

@Composable
fun FeuilleProprietes(e: Element, vm: ExplorerVM, ctx: Context, fermer: () -> Unit, renommer: () -> Unit) {
    val etat = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tailleDossier by remember(e.chemin) { mutableStateOf<Long?>(null) }
    var verdict by remember(e.chemin) { mutableStateOf<Verdict?>(null) }
    var hash by remember(e.chemin) { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()
    val cat = Categorie.de(e.ext)
    val origine = remember(e.chemin) { if (vm.dansCorbeille) Stockage.origine(e.fichier)?.absolutePath else null }
    ModalBottomSheet(onDismissRequest = fermer, sheetState = etat) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icone(e, 56); Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(nomAffiche(e), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(if (e.dossier) "Dossier" else cat.libelle + " · ." + e.ext, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(14.dp))
            Propriete("Emplacement", e.fichier.parentFile?.absolutePath?.removePrefix(Stockage.racine.absolutePath)?.ifEmpty { "/" } ?: "")
            if (origine != null) Propriete("Venait de", origine.removePrefix(Stockage.racine.absolutePath))
            if (e.dossier) {
                Propriete("Contenu", "${e.nbEnfants} élément(s)")
                Propriete("Taille totale", tailleDossier?.let { taille(it) } ?: "—")
                if (tailleDossier == null) TextButton(onClick = { portee.launch { tailleDossier = withContext(Dispatchers.IO) { Stockage.tailleTotale(e.fichier) } } }) { Text("Calculer la taille") }
            } else {
                Propriete("Taille", taille(e.taille) + " (" + "%,d".format(Locale.FRANCE, e.taille) + " octets)")
                verdict?.let { v -> Propriete("Sécurité", (if (v.niveau == 2) "☣️ Dangereux : " else if (v.niveau == 1) "⚠️ Attention : " else "✅ ") + v.raisons.joinToString(" · ")) }
                hash?.let { Propriete("SHA-256", it) }
            }
            Propriete("Modifié le", date(e.modifie))
            Spacer(Modifier.height(14.dp))
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                if (!vm.dansCorbeille) {
                    if (!e.dossier) {
                        Commande("👁️", "Ouvrir", true) { fermer(); vm.ouvrir(e.fichier, ctx) }
                        Commande("📲", "Ouvrir avec", true) { ouvrirFichier(ctx, e.fichier) }
                        Commande("📤", "Partager", true) { partager(ctx, listOf(e.fichier)) }
                        Commande("🛡️", "Analyser", verdict == null) { portee.launch { verdict = withContext(Dispatchers.IO) { Securite.analyser(e.fichier) } } }
                        Commande("🔏", "Empreinte", hash == null) { portee.launch { hash = withContext(Dispatchers.IO) { Securite.sha256(e.fichier) } } }
                        if (e.ext in EXT_TEXTE && e.taille < 1024 * 1024) {
                            Commande("📋", "Copier le contenu", true) { val t = e.fichier.readText(); copierTexte(ctx, t); vm.message = "📋 Contenu copié : ${t.length} caractères" }
                            Commande("✏️", "Modifier", true) { fermer(); vm.editeur = e.fichier }
                        }
                        if ((verdict?.niveau ?: 0) >= 1) Commande("☣️", "Quarantaine", true) { fermer(); vm.mettreEnQuarantaine(e.fichier, verdict?.raisons?.first() ?: "") }
                    } else {
                        Commande("📌", if (e.chemin in vm.epingles) "Désépingler" else "Épingler", true) { vm.epingler(e.fichier) }
                        Commande("📑", "Nouvel onglet", true) { fermer(); vm.nouvelOnglet(e.fichier) }
                    }
                    Commande("🏷️", "Renommer", true) { renommer() }
                    Commande("🔗", "Copier le chemin", true) { copierTexte(ctx, e.chemin); vm.message = "Chemin copié" }
                } else Commande("♻️", "Restaurer", true) { vm.selection = setOf(e.chemin); vm.restaurerSelection(); fermer() }
            }
        }
    }
}

@Composable
fun Propriete(nom: String, valeur: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(nom, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(110.dp))
        Text(valeur, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

// --- Lecteurs intégrés : PDF, images, audio, vidéo, texte et code ---
@Composable
fun Lecteur(vm: ExplorerVM, f: File, ctx: Context) {
    val ext = f.extension.lowercase(Locale.ROOT)
    val cat = Categorie.de(ext)
    Surface(Modifier.fillMaxSize(), color = if (cat == Categorie.IMAGE || cat == Categorie.VIDEO) Color.Black else MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(LushiNuit).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                BoutonTexte("←", Color.White) { vm.lecteur = null }
                Text(f.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (ext in EXT_TEXTE && f.canWrite()) BoutonTexte("✏️", Color.White) { vm.lecteur = null; vm.editeur = f }
                BoutonTexte("📤", Color.White) { partager(ctx, listOf(f)) }
                BoutonTexte("📲", Color.White) { ouvrirFichier(ctx, f) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    ext == "pdf" -> LecteurPdf(f)
                    cat == Categorie.IMAGE -> LecteurImage(vm, f)
                    cat == Categorie.VIDEO || cat == Categorie.AUDIO -> LecteurMedia(f, cat == Categorie.AUDIO)
                    else -> LecteurTexte(f)
                }
            }
        }
    }
}

class DocumentPdf(f: File) {
    private val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    private val rendu = PdfRenderer(pfd)
    val pages: Int get() = rendu.pageCount
    @Synchronized fun page(i: Int, largeur: Int): Bitmap {
        val p = rendu.openPage(i)
        val h = (largeur.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
        val b = Bitmap.createBitmap(largeur, h, Bitmap.Config.ARGB_8888)
        b.eraseColor(android.graphics.Color.WHITE)
        p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        p.close()
        return b
    }
    @Synchronized fun fermer() { try { rendu.close(); pfd.close() } catch (e: Exception) { } }
}

@Composable
fun LecteurPdf(f: File) {
    val doc = remember(f.absolutePath) { try { DocumentPdf(f) } catch (e: Exception) { null } }
    DisposableEffect(f.absolutePath) { onDispose { doc?.fermer() } }
    if (doc == null) { Text("Ce PDF est protégé ou abîmé. Essaie « Ouvrir avec » (📲).", Modifier.padding(24.dp)); return }
    val largeur = (LocalConfiguration.current.screenWidthDp * 2).coerceAtMost(1600)
    var zoom by remember { mutableStateOf(1f) }
    var decalage by remember { mutableStateOf(0f) }
    val etat = rememberTransformableState { z, pan, _ -> zoom = (zoom * z).coerceIn(1f, 4f); decalage = if (zoom <= 1f) 0f else decalage + pan.x }
    Box(Modifier.fillMaxSize().transformable(etat)) {
        LazyColumn(Modifier.fillMaxSize().graphicsLayer(scaleX = zoom, scaleY = zoom, translationX = decalage), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(doc.pages) { i ->
                val b by produceState<ImageBitmap?>(null, i) { value = withContext(Dispatchers.IO) { try { doc.page(i, largeur).asImageBitmap() } catch (e: Exception) { null } } }
                val img = b
                if (img != null) Image(img, contentDescription = "Page ${i + 1}", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                else Box(Modifier.fillMaxWidth().height(400.dp).background(Color.White), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
        Text("${doc.pages} page(s) · pince pour zoomer", fontSize = 12.sp, color = Color.White, modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xAA000000)).padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

@Composable
fun LecteurImage(vm: ExplorerVM, depart: File) {
    val images = remember(depart.absolutePath) {
        (depart.parentFile?.listFiles()?.filter { it.isFile && Categorie.de(it.extension.lowercase(Locale.ROOT)) == Categorie.IMAGE }?.sortedBy { it.name.lowercase(Locale.ROOT) }) ?: listOf(depart)
    }
    var index by remember(depart.absolutePath) { mutableStateOf(images.indexOfFirst { it.absolutePath == depart.absolutePath }.coerceAtLeast(0)) }
    val f = images.getOrElse(index) { depart }
    val image by produceState<ImageBitmap?>(null, f.absolutePath) { value = withContext(Dispatchers.IO) { Miniatures.grandeImage(f)?.asImageBitmap() } }
    var zoom by remember(f.absolutePath) { mutableStateOf(1f) }
    var dx by remember(f.absolutePath) { mutableStateOf(0f) }
    var dy by remember(f.absolutePath) { mutableStateOf(0f) }
    val etat = rememberTransformableState { z, pan, _ -> zoom = (zoom * z).coerceIn(1f, 6f); if (zoom > 1f) { dx += pan.x; dy += pan.y } else { dx = 0f; dy = 0f } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val img = image
        if (img != null) Image(img, contentDescription = f.name, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().transformable(etat).graphicsLayer(scaleX = zoom, scaleY = zoom, translationX = dx, translationY = dy))
        else CircularProgressIndicator(Modifier.align(Alignment.Center))
        Row(Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xAA000000)), verticalAlignment = Alignment.CenterVertically) {
            BoutonTexte("◀", Color.White, actif = index > 0) { index-- }
            Text("${index + 1} / ${images.size}", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp))
            BoutonTexte("▶", Color.White, actif = index < images.size - 1) { index++ }
        }
    }
}

@Composable
fun LecteurMedia(f: File, audio: Boolean) {
    var vue by remember { mutableStateOf<VideoView?>(null) }
    DisposableEffect(f.absolutePath) { onDispose { vue?.stopPlayback() } }
    Box(Modifier.fillMaxSize().background(if (audio) LushiNuit else Color.Black), contentAlignment = Alignment.Center) {
        if (audio) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.align(Alignment.TopCenter).padding(top = 60.dp)) {
            Text("🎵", fontSize = 80.sp); Spacer(Modifier.height(12.dp))
            Text(f.nameWithoutExtension, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
        }
        AndroidView(factory = { c ->
            VideoView(c).apply {
                val mc = MediaController(c); mc.setAnchorView(this); setMediaController(mc)
                setVideoPath(f.absolutePath)
                setOnPreparedListener { start(); mc.show(0) }
                vue = this
            }
        }, modifier = if (audio) Modifier.fillMaxWidth().height(2.dp) else Modifier.fillMaxSize())
    }
}

@Composable
fun LecteurTexte(f: File) {
    val lignes by produceState<List<String>?>(null, f.absolutePath) { value = withContext(Dispatchers.IO) { try { Stockage.lireTexte(f).lines() } catch (e: Exception) { listOf("Lecture impossible : ${e.message}") } } }
    val l = lignes
    if (l == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return }
    val largeurNum = l.size.toString().length
    LazyColumn(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
        itemsIndexed(l) { i, t ->
            Row {
                Text((i + 1).toString().padStart(largeurNum), fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, end = 10.dp))
                Text(t, fontFamily = FontFamily.Monospace, fontSize = 12.sp, softWrap = false)
            }
        }
    }
}

// --- Éditeur de texte et de code ---
@Composable
fun Editeur(vm: ExplorerVM, f: File, ctx: Context) {
    var valeur by remember(f.absolutePath) { mutableStateOf(TextFieldValue("")) }
    var original by remember(f.absolutePath) { mutableStateOf<String?>(null) }
    var quitter by remember { mutableStateOf(false) }
    LaunchedEffect(f.absolutePath) { val t = withContext(Dispatchers.IO) { try { f.readText() } catch (e: Exception) { "" } }; original = t; valeur = TextFieldValue(t) }
    val modifie = original != null && valeur.text != original
    fun enregistrer() {
        try {
            File(f.parentFile, "." + f.name + ".avant").writeText(original ?: "")
            f.writeText(valeur.text); original = valeur.text
            vm.message = "💾 Enregistré (${valeur.text.length} caractères). L'ancienne version est gardée."
        } catch (e: Exception) { vm.message = "Impossible d'enregistrer : ${e.message}" }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(LushiNuit).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                BoutonTexte("←", Color.White) { if (modifie) quitter = true else vm.editeur = null }
                Column(Modifier.weight(1f)) {
                    Text((if (modifie) "● " else "") + f.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${valeur.text.length} caractères · ${valeur.text.count { it == '\n' } + 1} lignes", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                }
                BoutonTexte("📋", Color.White) { copierTexte(ctx, valeur.text); vm.message = "📋 ${valeur.text.length} caractères copiés" }
                BoutonTexte("💾", Color.White, actif = modifie) { enregistrer() }
            }
            if (original == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else BasicTextField(
                value = valeur, onValueChange = { valeur = it },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp)
            )
        }
    }
    if (quitter) AlertDialog(onDismissRequest = { quitter = false }, title = { Text("Enregistrer les changements ?") },
        confirmButton = { TextButton(onClick = { enregistrer(); quitter = false; vm.editeur = null }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = { quitter = false; vm.editeur = null }) { Text("Quitter sans enregistrer", color = MaterialTheme.colorScheme.error) } })
}

// --- Écrans du centre de gestion ---
@Composable
fun Carte(titre: String, contenu: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) { Text(titre, fontWeight = FontWeight.Bold, fontSize = 16.sp); Spacer(Modifier.height(8.dp)); contenu() }
    }
}

@Composable
fun Bouton(t: String, principal: Boolean = true, actif: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = actif, modifier = Modifier.padding(end = 8.dp, top = 4.dp),
        colors = if (principal) ButtonDefaults.buttonColors(containerColor = LushiBleu, contentColor = Color.White) else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface)) { Text(t) }
}

@Composable
fun LigneFichier(e: Element, info: String, ctx: Context, vm: ExplorerVM, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { vm.ouvrir(e.fichier, ctx) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icone(e, 36); Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(e.nom, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(info, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        action?.invoke()
    }
}

@Composable
fun EcranAccueil(vm: ExplorerVM, ctx: Context) {
    LaunchedEffect(Unit) { if (vm.bilan == null && vm.bilanProgres == null) vm.analyserTelephone() }
    val (libre, total) = Stockage.espace()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            Carte("💽 Mémoire du téléphone") {
                LinearProgressIndicator(progress = { if (total > 0) ((total - libre).toFloat() / total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)), color = if (libre < total / 10) LushiRouge else LushiBleu)
                Text("${taille(total - libre)} utilisés · ${taille(libre)} libres sur ${taille(total)}", fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                vm.bilanProgres?.let { Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) { CircularProgressIndicator(Modifier.size(18.dp)); Spacer(Modifier.width(10.dp)); Text(it, fontSize = 13.sp) } }
                if (vm.bilanProgres == null) Bouton("⟳ Analyser à nouveau", principal = false) { vm.analyserTelephone() }
            }
        }
        val b = vm.bilan
        if (b != null) {
            item {
                Carte("📊 Ce qui prend de la place (${b.nb} fichiers)") {
                    b.categories.entries.sortedByDescending { it.value }.forEach { (c, t) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(c.icone + " " + c.libelle, Modifier.width(140.dp), fontSize = 14.sp)
                            Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                Box(Modifier.fillMaxWidth((t.toFloat() / b.total.coerceAtLeast(1)).coerceIn(0.01f, 1f)).fillMaxHeight().background(c.couleur))
                            }
                            Text(taille(t), Modifier.width(76.dp), fontSize = 12.sp, textAlign = TextAlign.End)
                        }
                    }
                }
            }
            if (b.doublons.isNotEmpty()) item {
                Carte("👯 Doublons : ${taille(b.doublons.sumOf { g -> g[0].taille * (g.size - 1) })} à libérer") {
                    Text("La copie la plus ancienne est gardée ; les autres peuvent aller à la corbeille.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    b.doublons.take(15).forEach { g ->
                        Spacer(Modifier.height(6.dp))
                        g.forEachIndexed { i, e -> LigneFichier(e, (if (i == 0) "✅ gardé · " else "copie · ") + taille(e.taille) + " · " + (e.fichier.parentFile?.name ?: ""), ctx, vm) }
                    }
                    Bouton("🗑️ Mettre toutes les copies à la corbeille") { vm.mettreALaCorbeille(b.doublons.flatMap { it.drop(1) }.map { it.fichier }) }
                }
            }
            if (b.gros.isNotEmpty()) item {
                Carte("🐘 Gros fichiers (plus de 50 Mo)") {
                    b.gros.forEach { e -> LigneFichier(e, taille(e.taille) + " · " + (e.fichier.parentFile?.name ?: ""), ctx, vm) { BoutonTexte("🗑️") { vm.mettreALaCorbeille(listOf(e.fichier)) } } }
                }
            }
            if (b.recents.isNotEmpty()) item {
                Carte("📥 Téléchargements récents") { b.recents.forEach { e -> LigneFichier(e, taille(e.taille) + " · " + date(e.modifie), ctx, vm) } }
            }
        }
    }
}

@Composable
fun EcranCoffre(vm: ExplorerVM, ctx: Context) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var edition by remember { mutableStateOf<Cle?>(null) }
    var visibles by remember { mutableStateOf(setOf<String>()) }
    if (!vm.pinDefini) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            Carte("🔐 Créer ton coffre à clés") {
                Text("Garde ici tes jetons GitHub, tes clés d'IA (Gemini, OpenRouter…) et tes mots de passe. Tout est chiffré par la puce de sécurité du téléphone (Keystore Android) et protégé par ton PIN ou ton empreinte.\n\nChoisis un PIN de 4 à 8 chiffres (6 conseillé) et retiens-le bien.", fontSize = 14.sp)
                Spacer(Modifier.height(10.dp)); ChampPin(p1, { p1 = it }, "Nouveau PIN"); Spacer(Modifier.height(8.dp)); ChampPin(p2, { p2 = it }, "Répète le PIN")
                Bouton("Créer le coffre", actif = p1.length >= 4) { if (p1 != p2) vm.message = "Les deux PIN ne sont pas pareils" else if (vm.definirPin(p1)) vm.ouvrirCoffre() }
            }
        }
        return
    }
    if (!vm.coffreOuvert) { EcranVerrou(vm, "Coffre à clés") { vm.ouvrirCoffre() }; return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            Row(Modifier.padding(horizontal = 12.dp)) {
                Bouton("＋ Ajouter une clé") { edition = Cle(UUID.randomUUID().toString(), "", "github", "", "") }
                Bouton("🔒 Fermer", principal = false) { vm.fermerCoffre() }
            }
        }
        if (vm.cles.isEmpty()) item { Carte("Le coffre est vide") { Text("Ajoute ta première clé : un jeton GitHub, une clé Gemini…", fontSize = 14.sp) } }
        items(vm.cles, key = { it.id }) { c ->
            Carte((when (c.type) { "github" -> "🐙 "; "ia" -> "🤖 "; "mdp" -> "🔑 "; else -> "📝 " }) + c.nom) {
                Text(if (c.id in visibles) c.valeur else "••••••••" + c.valeur.takeLast(4), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                if (c.note.isNotEmpty()) Text(c.note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row {
                    BoutonTexte("👁") { visibles = if (c.id in visibles) visibles - c.id else visibles + c.id }
                    BoutonTexte("📋") { copierTexte(ctx, c.valeur); vm.message = "📋 Copié : colle-le tout de suite où tu en as besoin" }
                    BoutonTexte("✏️") { edition = c }
                    BoutonTexte("🗑️") { vm.supprimerCle(c) }
                }
            }
        }
    }
    edition?.let { c ->
        var nom by remember(c.id) { mutableStateOf(c.nom) }
        var type by remember(c.id) { mutableStateOf(c.type) }
        var valeur by remember(c.id) { mutableStateOf(c.valeur) }
        var note by remember(c.id) { mutableStateOf(c.note) }
        AlertDialog(onDismissRequest = { edition = null }, title = { Text(if (c.nom.isEmpty()) "Nouvelle clé" else "Modifier la clé") },
            text = {
                Column {
                    OutlinedTextField(nom, { nom = it }, label = { Text("Nom (ex. GitHub Lushi, Gemini)") }, singleLine = true)
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                        listOf("github" to "🐙 GitHub", "ia" to "🤖 IA", "mdp" to "🔑 Mot de passe", "autre" to "📝 Autre").forEach { (k, l) ->
                            Text(l, fontSize = 13.sp, modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(8.dp)).background(if (type == k) LushiBleu else MaterialTheme.colorScheme.surfaceVariant).clickable { type = k }.padding(horizontal = 10.dp, vertical = 6.dp), color = if (type == k) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    OutlinedTextField(valeur, { valeur = it }, label = { Text("Valeur (clé, jeton, mot de passe)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                    OutlinedTextField(note, { note = it }, label = { Text("Note (facultatif)") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(enabled = nom.isNotBlank() && valeur.isNotBlank(), onClick = { vm.enregistrerCle(Cle(c.id, nom.trim(), type, valeur.trim(), note.trim())); edition = null }) { Text("Mettre au coffre") } },
            dismissButton = { TextButton(onClick = { edition = null }) { Text("Annuler") } })
    }
}

@Composable
fun EcranPrive(vm: ExplorerVM, ctx: Context) {
    if (!vm.pinDefini) { Column(Modifier.padding(vertical = 8.dp)) { Carte("🔒 Dossier privé") { Text("Crée d'abord ton PIN dans 🔐 Coffre à clés : il protège aussi le dossier privé.", fontSize = 14.sp); Bouton("Aller au coffre") { vm.ecran = Ecran.COFFRE } } }; return }
    if (!vm.coffreOuvert) { EcranVerrou(vm, "Dossier privé") { vm.ouvrirCoffre() }; return }
    LaunchedEffect(Unit) { vm.chargerPrives() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item { Carte("🔒 Dossier privé (${vm.prives.size})") { Text("Ces fichiers sont chiffrés et invisibles pour la galerie, WhatsApp et les autres applications. Pour en ajouter : sélectionne des fichiers dans l'explorateur, puis ⋯ Plus → 🔒 Mettre dans le dossier privé.", fontSize = 13.sp) } }
        items(vm.prives, key = { it.id }) { e ->
            val el = Element(File(e.nom), e.nom, false, e.taille, e.date, 0)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).clickable { vm.ouvrirPrive(e, ctx) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icone(el, 40); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { Text(e.nom, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(taille(e.taille) + " · ajouté le " + date(e.date), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                BoutonTexte("📤") { vm.sortirPrive(e) }
                BoutonTexte("🗑️") { vm.effacerPrive(e) }
            }
        }
    }
}

@Composable
fun EcranQuarantaine(vm: ExplorerVM) {
    LaunchedEffect(Unit) { vm.chargerQuarantaine() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item { Carte("☣️ Quarantaine (${vm.quarantaine.size})") { Text("Les fichiers dangereux sont enfermés ici : aucune application ne peut les ouvrir. Tu peux les détruire, ou les remettre à leur place si tu es sûr d'eux.", fontSize = 13.sp) } }
        items(vm.quarantaine, key = { it.stockage }) { e ->
            Carte("☣️ " + e.nom) {
                Text(e.raison, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                Text("Venait de : " + e.origine.removePrefix(Stockage.racine.absolutePath) + " · " + date(e.date), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row { Bouton("🔥 Détruire") { vm.detruireQuarantaine(e) }; Bouton("Remettre", principal = false) { vm.sortirDeQuarantaine(e) } }
            }
        }
    }
}

@Composable
fun EcranGitHub(vm: ExplorerVM, ctx: Context) {
    var edition by remember { mutableStateOf<Depot?>(null) }
    val d = vm.ghDepot
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        if (!vm.coffreOuvert) item { Carte("🔐 Coffre fermé") { Text("Les jetons GitHub sont gardés dans le coffre. Ouvre-le pour utiliser tes dépôts.", fontSize = 14.sp); Bouton("Ouvrir le coffre") { vm.ecran = Ecran.COFFRE } } }
        item {
            Carte("🐙 Mes dépôts (${vm.depots.size})") {
                vm.depots.forEach { x ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { vm.ghOuvrir(x, "") }) { Text(x.nom, fontWeight = FontWeight.Bold); Text(x.proprio + "/" + x.repo + " · " + x.branche, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        BoutonTexte("⚙") { vm.ghFabrications(x) }
                        BoutonTexte("✏️") { edition = x }
                        BoutonTexte("🗑️") { vm.supprimerDepot(x) }
                    }
                }
                Bouton("＋ Ajouter un dépôt") { edition = Depot(UUID.randomUUID().toString(), "", vm.depots.firstOrNull()?.proprio ?: "micheltshiepela331-gif", "", "main", "") }
                Text("Touche un dépôt pour l'ouvrir comme un disque. ⚙ montre ses fabrications (APK).", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        vm.ghErreur?.let { item { Carte("❌ Problème") { Text(it, color = MaterialTheme.colorScheme.error) } } }
        if (vm.ghChargement) item { Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        vm.ghExecutions?.let { ex -> item {
            Carte("⚙ Fabrications de « ${d?.nom ?: ""} »") {
                ex.forEach { r ->
                    Row(Modifier.fillMaxWidth().clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.url))) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(when { r.etat != "completed" -> "🟡"; r.conclusion == "success" -> "✅"; else -> "❌" }, fontSize = 18.sp); Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) { Text(r.nom, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(r.date + " · " + (if (r.etat != "completed") "en cours" else r.conclusion), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                Bouton("⟳ Actualiser", principal = false) { d?.let { vm.ghFabrications(it) } }
            }
        } }
        if (d != null && vm.ghExecutions == null && !vm.ghChargement && vm.ghErreur == null) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BoutonTexte("↑", actif = vm.ghChemin.isNotEmpty()) { vm.ghOuvrir(d, vm.ghChemin.substringBeforeLast('/', "")) }
                    Text("🐙 " + d.repo + (if (vm.ghChemin.isEmpty()) "" else " / " + vm.ghChemin), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                Text("Touche un fichier pour le ramener dans « ${vm.onglets[vm.actif.coerceIn(0, vm.onglets.size - 1)].dossier.name.ifEmpty { "Ce téléphone" }} ».", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
            }
            items(vm.ghListe, key = { it.chemin }) { x ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface)
                    .clickable { if (x.dossier) vm.ghOuvrir(d, x.chemin) else vm.ghRamener(x) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (x.dossier) "📁" else "📄", fontSize = 20.sp); Spacer(Modifier.width(10.dp))
                    Text(x.nom, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!x.dossier) Text(taille(x.taille) + "  ⬇", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    edition?.let { x ->
        var nom by remember(x.id) { mutableStateOf(x.nom) }
        var proprio by remember(x.id) { mutableStateOf(x.proprio) }
        var repo by remember(x.id) { mutableStateOf(x.repo) }
        var branche by remember(x.id) { mutableStateOf(x.branche) }
        var cle by remember(x.id) { mutableStateOf(x.cleId) }
        AlertDialog(onDismissRequest = { edition = null }, title = { Text(if (x.repo.isEmpty()) "Nouveau dépôt" else "Modifier le dépôt") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(nom, { nom = it }, label = { Text("Nom affiché") }, singleLine = true)
                    OutlinedTextField(proprio, { proprio = it }, label = { Text("Utilisateur GitHub") }, singleLine = true)
                    OutlinedTextField(repo, { repo = it }, label = { Text("Dépôt (ex. Lushi-Fichiers)") }, singleLine = true)
                    OutlinedTextField(branche, { branche = it }, label = { Text("Branche") }, singleLine = true)
                    Text("Jeton (clé du coffre) :", fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    if (!vm.coffreOuvert) Text("Ouvre le coffre pour choisir la clé.", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    vm.cles.forEach { c ->
                        Row(Modifier.fillMaxWidth().clickable { cle = c.id }.padding(6.dp)) { Text(if (cle == c.id) "◉ " else "○ ", color = MaterialTheme.colorScheme.primary); Text(c.nom) }
                    }
                }
            },
            confirmButton = { TextButton(enabled = repo.isNotBlank() && proprio.isNotBlank() && cle.isNotEmpty(), onClick = { vm.enregistrerDepot(Depot(x.id, nom.ifBlank { repo }.trim(), proprio.trim(), repo.trim(), branche.ifBlank { "main" }.trim(), cle)); edition = null }) { Text("Enregistrer") } },
            dismissButton = { TextButton(onClick = { edition = null }) { Text("Annuler") } })
    }
}

@Composable
fun EcranWifi(vm: ExplorerVM) {
    val adr = vm.wifiAdresse
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Carte("📶 Partage Wi-Fi, sans Internet") {
            Text("Envoie et reçois des fichiers entre ce téléphone et ta tablette (ou un ordinateur). Les deux appareils doivent être sur le même Wi-Fi, ou l'un connecté au point d'accès de l'autre. L'autre appareil n'a besoin que de son navigateur.", fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            if (adr == null) {
                Text("Dossier partagé : " + vm.dossier.name.ifEmpty { "Ce téléphone" }, fontWeight = FontWeight.Bold)
                Text("(Va d'abord dans le dossier voulu avec l'explorateur.)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Bouton("▶ Démarrer le partage") { vm.demarrerWifi(vm.dossier) }
            } else {
                Text("Sur l'autre appareil, ouvre le navigateur et tape :", fontSize = 14.sp)
                Text(adr, fontSize = 26.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 10.dp))
                Text("Dossier partagé : " + (vm.wifiDossier?.name ?: ""), fontSize = 13.sp)
                Text("Les fichiers reçus arrivent dans ce dossier. Garde cet écran ouvert pendant le transfert.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Bouton("■ Arrêter le partage") { vm.arreterWifi() }
            }
        }
    }
}

@Composable
fun EcranAtelier(vm: ExplorerVM, ctx: Context, demander: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Carte("📋 Presse-papiers ↔ fichiers") {
            Text("Code reçu de Claude ou d'une IA ? Copie-le, puis crée directement le fichier dans le dossier ouvert (" + vm.dossier.name.ifEmpty { "Ce téléphone" } + ").", fontSize = 14.sp)
            Row { Bouton("📋 Coller comme fichier") { vm.ecran = Ecran.EXPLORER; demander("collerFichier") }; Bouton("📝 Fichier vide", principal = false) { vm.ecran = Ecran.EXPLORER; demander("fichier") } }
            Text("Pour copier le contenu d'un fichier (index.html, apk.yml…) : appui long dessus → ℹ️ Propriétés → 📋 Copier le contenu. Le nombre de caractères s'affiche, pour ton clavier.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
        Carte("⚙ Fabrications APK") {
            Text("Suis la fabrication de tes applications sur GitHub (Kalamu, MicaCode Studio, Lushi…) : 🐙 GitHub → bouton ⚙ à côté du dépôt.", fontSize = 14.sp)
            Bouton("Ouvrir GitHub") { vm.ecran = Ecran.GITHUB }
        }
        Carte("✏️ Éditeur de code") {
            Text("Touche un fichier .html, .js, .css, .kt, .yml… pour le lire avec les numéros de ligne, puis ✏️ pour le modifier. À chaque enregistrement, l'ancienne version est gardée à côté (fichier caché « .nom.avant »).", fontSize = 14.sp)
        }
    }
}

@Composable
fun EcranReglages(vm: ExplorerVM) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Carte("🎨 Apparence") {
            Text("Thème", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row { listOf("auto" to "◐ Auto", "clair" to "☀️ Clair", "sombre" to "🌙 Sombre").forEach { (k, l) -> Choix(l, vm.theme == k) { vm.theme = k; vm.regler("theme", k) } } }
            Spacer(Modifier.height(8.dp))
            Text("Taille des icônes", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row { listOf(44 to "Petites", 56 to "Moyennes", 76 to "Grandes").forEach { (k, l) -> Choix(l, vm.tailleIcones == k) { vm.tailleIcones = k; vm.regler("tailleIcones", k) } } }
        }
        Carte("👤 Mode d'utilisation") {
            Row { Choix("🙂 Simple", !vm.modeDev) { vm.modeDev = false; vm.regler("modeDev", false) }; Choix("👨‍💻 Développeur", vm.modeDev) { vm.modeDev = true; vm.regler("modeDev", true) } }
            Text(if (vm.modeDev) "Tout est visible : GitHub, Atelier, coller comme fichier." else "Les outils de développeur sont cachés : l'essentiel, simplement.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
        Carte("🔐 Sécurité") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Verrouiller l'application à l'ouverture", Modifier.weight(1f), fontSize = 14.sp)
                Switch(checked = vm.verrouActif, enabled = vm.pinDefini, onCheckedChange = { vm.verrouActif = it; vm.regler("verrou", it) })
            }
            if (!vm.pinDefini) Text("Crée d'abord ton PIN dans 🔐 Coffre à clés.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                Text("Changer le PIN (le coffre doit être ouvert) :", fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                ChampPin(p1, { p1 = it }, "Nouveau PIN"); Spacer(Modifier.height(6.dp)); ChampPin(p2, { p2 = it }, "Répète le PIN")
                Bouton("Changer le PIN", actif = vm.coffreOuvert && p1.length >= 4) { if (p1 != p2) vm.message = "Les deux PIN ne sont pas pareils" else if (vm.definirPin(p1)) { p1 = ""; p2 = "" } }
            }
        }
        Carte("ℹ️ À propos") { Text("Lushi Explorer 0.2 · LushiPratique, Lubumbashi\nKotlin + Jetpack Compose", fontSize = 13.sp) }
    }
}

@Composable
fun Choix(t: String, actif: Boolean, onClick: () -> Unit) {
    Text(t, fontSize = 14.sp, color = if (actif) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(end = 8.dp, top = 4.dp).clip(RoundedCornerShape(10.dp)).background(if (actif) LushiBleu else MaterialTheme.colorScheme.surfaceVariant).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 8.dp))
}

// ============================================================================
// 5. OUTILS
// ============================================================================
fun taille(o: Long): String = when {
    o < 1024 -> "$o o"
    o < 1024L * 1024 -> String.format(Locale.FRANCE, "%.1f Ko", o / 1024.0)
    o < 1024L * 1024 * 1024 -> String.format(Locale.FRANCE, "%.1f Mo", o / 1048576.0)
    else -> String.format(Locale.FRANCE, "%.2f Go", o / 1073741824.0)
}

fun date(t: Long): String = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(t))
fun dateCourte(t: Long): String = SimpleDateFormat("dd/MM/yy", Locale.FRANCE).format(Date(t))

fun mimeDe(f: File): String {
    val ext = f.extension.lowercase(Locale.ROOT)
    if (ext == "apk") return "application/vnd.android.package-archive"
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
}

fun nomAffiche(e: Element): String = if (e.fichier.parentFile?.absolutePath == Stockage.corbeille.absolutePath) e.nom.substringAfter("__") else e.nom
fun uriDe(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fichiers", f)

fun ouvrirFichier(ctx: Context, f: File) {
    try {
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uriDe(ctx, f), mimeDe(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Ouvrir « ${f.name} » avec").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) { Toast.makeText(ctx, "Aucune application ne sait ouvrir ce fichier", Toast.LENGTH_LONG).show() }
}

fun partager(ctx: Context, fichiers: List<File>) {
    val l = fichiers.filter { it.isFile }
    if (l.isEmpty()) return
    try {
        val uris = ArrayList(l.map { uriDe(ctx, it) })
        val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]).setType(mimeDe(l[0]))
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris).setType("*/*")
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Envoyer ${l.size} fichier(s)").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) { Toast.makeText(ctx, "Partage impossible : ${e.message}", Toast.LENGTH_LONG).show() }
}

fun copierTexte(ctx: Context, t: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Lushi Explorer", t))
}
