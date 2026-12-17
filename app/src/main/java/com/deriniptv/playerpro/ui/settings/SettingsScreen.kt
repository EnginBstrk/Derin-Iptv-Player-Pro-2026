package com.deriniptv.playerpro.ui.settings

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deriniptv.playerpro.data.repository.CategoryItem
import com.deriniptv.playerpro.data.repository.XtreamRepository
import com.deriniptv.playerpro.ui.theme.*
import org.json.JSONObject
import java.io.File

const val PREFS_NAME = "derin_iptv_prefs"

object SettingsStorage {
    private fun getFile(context: Context): File = File(context.applicationContext.filesDir, "derin_settings_v2.json")

    fun loadAll(context: Context): Map<String, Any> {
        val result = mutableMapOf<String, Any>()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.all.forEach { (k, v) -> if (v != null) result[k] = v }

        try {
            val file = getFile(context)
            if (file.exists()) {
                val json = JSONObject(file.readText())
                val keys = json.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    result[k] = json.get(k)
                }
            }
        } catch (_: Exception) {}
        return result
    }

    fun saveAll(context: Context, values: Map<String, Any>): Boolean {
        return try {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            val json = JSONObject()

            values.forEach { (k, v) ->
                when (v) {
                    is Boolean -> {
                        editor.putBoolean(k, v)
                        json.put(k, v)
                    }
                    is String -> {
                        editor.putString(k, v)
                        json.put(k, v)
                    }
                    is Int -> {
                        editor.putInt(k, v)
                        json.put(k, v)
                    }
                }
            }
            val prefOk = editor.commit()
            getFile(appCtx).writeText(json.toString())
            prefOk
        } catch (_: Exception) {
            false
        }
    }
}

data class SettingOption(
    val key: String = "",
    val title: String,
    val description: String,
    val isToggle: Boolean = false,
    val defaultBool: Boolean = false,
    val choices: List<String> = emptyList(),
    val defaultValue: String = ""
)

@Composable
fun SettingsScreen(
    liveCategories: List<CategoryItem> = emptyList(),
    vodCategories: List<CategoryItem> = emptyList(),
    seriesCategories: List<CategoryItem> = emptyList(),
    onEditLogin: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val prefs = remember { appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    var showHideGroupsDialog by remember { mutableStateOf(false) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var hiddenGroupIds by remember {
        mutableStateOf<Set<String>>(
            HashSet(prefs.getStringSet("hidden_group_ids", emptySet()) ?: emptySet())
        )
    }

       val categories = listOf(
        "Genel", "Catch-Up (TV Arşivi)", "Görünüm", "Kanallar", "Rehber",
        "Filmler ve Diziler", "Oynatma", "Altyazılar",
        "Uzaktan kumanda", "Ebeveyn kontrolü", "Yedekleme ve paylaşma", "Gelişmiş"
    )
    var selectedCategory by remember { mutableStateOf("Genel") }
    val firstCategoryFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(100)
        try { firstCategoryFocus.requestFocus() } catch (_: Exception) {}
    }

    val settingsMap = remember {
        mapOf(
            "Genel" to listOf(
                SettingOption("edit_login", "Oynatma listeleri", "Xtream Codes hesabını düzenle veya değiştir", choices = listOf("Düzenle >"), defaultValue = "Düzenle >"),
                SettingOption("startup_list", "Açılış listesi", "Uygulamanın hangi listeyle açılacağı", choices = listOf("Tüm kanallar", "Favoriler", "Son izlenen"), defaultValue = "Tüm kanallar"),
                SettingOption("split_vod", "Filmleri ve dizileri ayır", "Ana ekranda bir yerine iki kutucuk", isToggle = true, defaultBool = true),
                SettingOption("continue_last", "Son kanalla devam et", "Uygulama başlatıldığında en son izlenen kanalı aç", isToggle = true, defaultBool = false)
            ),
            "Catch-Up (TV Arşivi)" to listOf(
                SettingOption("catchup_enabled", "Catch-Up (Geri Sarma) Özelliği", "Destekleyen kanallarda geçmiş yayınları izle", isToggle = true, defaultBool = true),
                SettingOption("catchup_badge", "Kanal listesinde arşiv ikonu göster", "Catch-Up destekli kanalların yanında ⏪ işareti göster", isToggle = true, defaultBool = true),
                SettingOption("catchup_days", "Geçmiş yayın gün sınırı", "Sağlayıcı arşivinden çekilecek maksimum gün", choices = listOf("3 gün", "7 gün", "14 gün"), defaultValue = "7 gün"),
                SettingOption("catchup_format", "Arşiv yayın formatı", "Timeshift akış uzantısı (HLS / MPEG-TS)", choices = listOf("m3u8", "ts"), defaultValue = "m3u8")
            ),
            "Görünüm" to listOf(
                SettingOption("theme", "Tema", "Uygulama genelinde kullanılan renk", choices = listOf("Derin Lacivert", "Koyu Siyah", "Gece Mavisi"), defaultValue = "Derin Lacivert"),
                SettingOption("text_size", "Metin boyutu", "Listelerdeki kelimelerin büyüklüğü", choices = listOf("Küçük", "Normal", "Büyük"), defaultValue = "Normal"),
                SettingOption("channel_numbers", "Kanal listesinde numaralar", "Her kanal adının önündeki numara", isToggle = true, defaultBool = true)
            ),
            "Kanallar" to listOf(
                SettingOption("hide_groups", "Grupları gizle", "İstemediğiniz kanal, film veya dizi gruplarını gizleyin", choices = listOf("Yönet >"), defaultValue = "Yönet >"),
                SettingOption("sort_channels", "Kanalları sırala", "Sağlayıcı sırası, kanal numarası veya A'dan Z'ye", choices = listOf("Kanal numarası", "Sağlayıcı sırası", "A'dan Z'ye"), defaultValue = "Kanal numarası"),
                SettingOption("hide_empty", "Boş grupları gizle", "İçinde kanal bulunmayan grupları gizle", isToggle = true, defaultBool = true)
            ),
            "Rehber" to listOf(
                SettingOption("epg_enabled", "Program rehberi (EPG)", "İndir ve şimdiki/sonrakini göster", isToggle = true, defaultBool = true),
                SettingOption("epg_cache", "Rehber belleği", "Mi Stick RAM koruması için önbellek boyutu", choices = listOf("Düşük", "Normal", "Yüksek"), defaultValue = "Normal"),
                SettingOption("epg_days", "Kaçırılan yayın günleri", "Sağlayıcınıza bağlıdır", choices = listOf("3 gün", "7 gün"), defaultValue = "7 gün")
            ),
            "Filmler ve Diziler" to listOf(
                SettingOption("poster_quality", "Afiş kalitesi", "Düşük olan Mi Stick'te daha hızlı ve hafiftir", choices = listOf("Düşük", "Orta", "Yüksek"), defaultValue = "Orta"),
                SettingOption("next_countdown", "Sıradaki geri sayımı", "Sonraki bölüm başlamadan önceki saniye", choices = listOf("5 sn", "8 sn", "12 sn"), defaultValue = "8 sn")
            ),
            "Oynatma" to listOf(
                SettingOption("aspect_ratio", "Görüntü boyutu", "Videonun ekranı nasıl dolduracağı", choices = listOf("Doldur (kırp)", "Sığdır", "Genişlet"), defaultValue = "Sığdır"),
                SettingOption("data_saver", "Veri tasarrufu", "Düşük kaliteli akışları tercih et (Max 720p)", isToggle = true, defaultBool = false),
                SettingOption("fullscreen_num", "Tam ekranda kanal numarası", "Bilgi çubuğunda CH ve numara göster", isToggle = true, defaultBool = true)
            ),
            "Altyazılar" to listOf(
                SettingOption("sub_size", "Altyazı boyutu", "Resmin üzerinde altyazıların büyüklüğü", choices = listOf("%80", "%100", "%125", "%150"), defaultValue = "%100"),
                SettingOption("sub_lang", "Tercih edilen altyazı dili", "Altyazıların açıldığı dil", choices = listOf("Türkçe", "İngilizce", "Kapalı"), defaultValue = "Türkçe")
            ),
            "Uzaktan kumanda" to listOf(
                SettingOption("remote_ch", "Kanal değiştirme", "Tam ekranken yukarı ve aşağı tuşları", isToggle = true, defaultBool = true),
                SettingOption("remote_ok", "OK'a basılı tut", "Uzun basma kısayolu", choices = listOf("Menü", "Favoriye Ekle", "Kanal Bilgisi"), defaultValue = "Menü"),
                SettingOption("remote_back", "Geri tam ekrana döner", "Her ekrandan oynatılana dön", isToggle = true, defaultBool = false)
            ),
            "Ebeveyn kontrolü" to listOf(
                SettingOption("parental_lock", "Ebeveyn kontrolü", "Yetişkin kanallarını PIN koduyla gizle", isToggle = true, defaultBool = false),
                SettingOption("parental_pin", "PIN kodunu değiştir", "4 haneli güvenlik şifresi belirle", choices = listOf("0000", "1234", "2026"), defaultValue = "0000")
            ),
            "Yedekleme ve paylaşma" to listOf(
                SettingOption("backup", "Yerel ağ yedeği", "Ayarları ve favorileri yedekle", choices = listOf("Başlat >", "Yedeklendi ✓"), defaultValue = "Başlat >")
            ),
            "Gelişmiş" to listOf(
                SettingOption(
                    "buffer",
                    "Arabellek (Buffer)",
                    "Küçük hızlı geçer, büyük daha istikrarlıdır",
                    choices = listOf("Otomatik", "Düşük (5 sn)", "Normal (15 sn)", "Yüksek (30 sn)", "Maksimum (50 sn)"),
                    defaultValue = "Otomatik"
                ),
                SettingOption("auto_reconnect", "Canlı TV'yi yeniden bağla", "Kesilen kanalı otomatik yeniden dene", isToggle = true, defaultBool = true),
                SettingOption("reload_sec", "Donan kanalı yeniden yükle", "Bu kadar süre takıldıktan sonra", choices = listOf("5 sn", "10 sn", "15 sn", "20 sn"), defaultValue = "10 sn"),
                SettingOption("version", "Sürüm Bilgisi", "Derin İptv Player Pro 2026", choices = listOf("v2026.1.0"), defaultValue = "v2026.1.0")
            )
        )
    }

    val livePrefsState = remember {
        val savedDiskMap = SettingsStorage.loadAll(appContext)
        mutableStateMapOf<String, Any>().apply {
            settingsMap.values.flatten().forEach { opt ->
                if (opt.key.isNotEmpty()) {
                    val existing = savedDiskMap[opt.key]
                    if (opt.isToggle) {
                        put(opt.key, (existing as? Boolean) ?: opt.defaultBool)
                    } else {
                        put(opt.key, (existing?.toString()) ?: opt.defaultValue)
                    }
                }
            }
        }
    }

    fun persistAndExit(exitAfter: Boolean = false) {
        val ok = SettingsStorage.saveAll(appContext, livePrefsState.toMap())
        hasUnsavedChanges = false
        Toast.makeText(
            context,
            if (ok) "✓ Tüm ayarlar kalıcı olarak kaydedildi!" else "Ayarlar kaydedilemedi!",
            Toast.LENGTH_SHORT
        ).show()
        if (exitAfter) onBack()
    }

    BackHandler {
        if (showHideGroupsDialog) {
            showHideGroupsDialog = false
        } else {
            persistAndExit(exitAfter = true)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackgroundGradient)
            .padding(if (isPortrait) 14.dp else 28.dp)
    ) {
        Column(modifier = Modifier.weight(if (isPortrait) 0.38f else 0.32f).fillMaxHeight()) {
            Text("DERİN IPTV PRO 2026", color = AquaAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Ayarlar", color = Color.White, fontSize = if (isPortrait) 24.sp else 32.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))

            var saveBtnFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = when {
                            saveBtnFocused -> Color(0xFF22C55E)
                            hasUnsavedChanges -> Color(0xFF16A34A)
                            else -> Color(0xFF0F766E)
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                    .border(
                        width = if (saveBtnFocused) 2.dp else 1.dp,
                        color = if (saveBtnFocused) Color.White else AquaAccent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .onFocusChanged { saveBtnFocused = it.isFocused }
                    .clickable { persistAndExit(exitAfter = true) }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (hasUnsavedChanges) "💾 Değişiklikleri Kaydet" else "✓ Kaydet ve Çık",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(categories) { idx, category ->
                    var isFocused by remember { mutableStateOf(false) }
                    val isSelected = selectedCategory == category
                    val catMod = if (idx == 0) Modifier.focusRequester(firstCategoryFocus) else Modifier
                    Box(
                        modifier = catMod
                            .fillMaxWidth()
                            .background(
                                color = when {
                                    isFocused -> FocusedBlue
                                    isSelected -> CardDarkBlue
                                    else -> Color.Transparent
                                },
                                shape = RoundedCornerShape(8.dp)
                            )
                            .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                            .onFocusChanged { isFocused = it.isFocused }
                            .clickable { selectedCategory = category }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = category,
                            color = Color.White,
                            fontSize = if (isPortrait) 14.sp else 16.sp,
                            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(if (isPortrait) 0.62f else 0.68f).fillMaxHeight()) {
            Text(selectedCategory, color = Color.White, fontSize = if (isPortrait) 20.sp else 26.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(14.dp))
            val currentOptions = settingsMap[selectedCategory] ?: emptyList()

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(currentOptions, key = { "${selectedCategory}_${it.key}" }) { opt ->
                    var isFocused by remember { mutableStateOf(false) }

                    val currentBool = (livePrefsState[opt.key] as? Boolean) ?: opt.defaultBool
                    val currentStr = (livePrefsState[opt.key] as? String) ?: opt.defaultValue

                    val applyAction = {
                        when {
                            opt.key == "edit_login" -> onEditLogin()
                            opt.key == "hide_groups" -> showHideGroupsDialog = true
                            opt.key == "backup" -> {
                                livePrefsState[opt.key] = "Yedeklendi ✓"
                                hasUnsavedChanges = true
                                SettingsStorage.saveAll(appContext, livePrefsState.toMap())
                                Toast.makeText(context, "Ayarlar yedeklendi", Toast.LENGTH_SHORT).show()
                            }
                            opt.isToggle -> {
                                val nextBool = !currentBool
                                livePrefsState[opt.key] = nextBool
                                hasUnsavedChanges = true
                                SettingsStorage.saveAll(appContext, livePrefsState.toMap())
                                if (opt.key == "epg_enabled") {
                                    XtreamRepository.clearEpgCache()
                                }
                            }
                            opt.choices.isNotEmpty() -> {
                                val idx = opt.choices.indexOf(currentStr).coerceAtLeast(0)
                                val nextStr = opt.choices[(idx + 1) % opt.choices.size]
                                livePrefsState[opt.key] = nextStr
                                hasUnsavedChanges = true
                                SettingsStorage.saveAll(appContext, livePrefsState.toMap())
                                if (opt.key == "epg_cache" || opt.key == "epg_days") {
                                    XtreamRepository.clearEpgCache()
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isFocused) FocusedBlue else CardDarkBlue.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                            .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                            .onFocusChanged { isFocused = it.isFocused }
                            .clickable { applyAction() }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(opt.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(opt.description, color = TextSecondary, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        if (opt.isToggle) {
                            Switch(
                                checked = currentBool,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = AquaAccent
                                )
                            )
                        } else {
                            Text(
                                text = currentStr,
                                color = AquaAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

        if (showHideGroupsDialog) {
        val allGroups = remember(liveCategories, vodCategories, seriesCategories) {
            buildList {
                liveCategories.filter { it.id != "ALL" }.forEach { add("Canlı TV • ${it.name}" to "LIVE_${it.id}") }
                vodCategories.filter { it.id != "ALL" }.forEach { add("Film • ${it.name}" to "VOD_${it.id}") }
                seriesCategories.filter { it.id != "ALL" }.forEach { add("Dizi • ${it.name}" to "SERIES_${it.id}") }
            }
        }
        HideGroupsDialog(
            groups = allGroups,
            hiddenIds = hiddenGroupIds,
            onToggleGroup = { groupKey ->
                val updated = HashSet<String>(hiddenGroupIds)
                if (updated.contains(groupKey)) updated.remove(groupKey) else updated.add(groupKey)
                hiddenGroupIds = updated
                prefs.edit().putStringSet("hidden_group_ids", HashSet<String>(updated)).commit()
            },
            onClose = { showHideGroupsDialog = false }
        )
    }
}
@Composable
private fun HideGroupsDialog(
    groups: List<Pair<String, String>>,
    hiddenIds: Set<String>,
    onToggleGroup: (String) -> Unit,
    onClose: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }

    BackHandler { onClose() }

    LaunchedEffect(groups) {
        kotlinx.coroutines.delay(120)
        try {
            if (groups.isNotEmpty()) firstFocus.requestFocus() else closeFocus.requestFocus()
        } catch (_: Exception) {}
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD9000000)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .fillMaxHeight(0.84f)
                    .background(CardDarkBlue, RoundedCornerShape(16.dp))
                    .border(1.5.dp, AquaAccent, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Grupları Gizle (${hiddenIds.size} gizli)",
                        color = AquaAccent,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    var closeFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .focusRequester(closeFocus)
                            .background(if (closeFocused) AquaAccent else Color(0xFF0F172A), RoundedCornerShape(8.dp))
                            .border(1.dp, if (closeFocused) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                            .onFocusChanged { closeFocused = it.isFocused }
                            .focusable()
                            .clickable { onClose() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("✓ Tamam", color = if (closeFocused) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (groups.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Henüz yüklü grup bulunamadı.", color = TextSecondary, fontSize = 14.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(groups, key = { idx, item -> "${item.second}_$idx" }) { index, (label, keyId) ->
                            var isFocused by remember { mutableStateOf(false) }
                            val isHidden = hiddenIds.contains(keyId)
                            val focusMod = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier

                            Row(
                                modifier = focusMod
                                    .fillMaxWidth()
                                    .background(if (isFocused) FocusedBlue else Color(0xFF0F172A), RoundedCornerShape(8.dp))
                                    .border(1.5.dp, if (isFocused) AquaAccent else Color.Transparent, RoundedCornerShape(8.dp))
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .onKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown &&
                                            (event.key == Key.DirectionCenter || event.key == Key.Enter)
                                        ) {
                                            onToggleGroup(keyId)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    .focusable()
                                    .clickable { onToggleGroup(keyId) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    color = if (isHidden) TextSecondary else Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (isHidden) "🚫 Gizli" else "👁 Görünür",
                                    color = if (isHidden) Color(0xFFF87171) else AquaAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
