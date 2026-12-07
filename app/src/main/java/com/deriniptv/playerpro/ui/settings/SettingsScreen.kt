package com.deriniptv.playerpro.ui.settings

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deriniptv.playerpro.ui.theme.*

data class SettingOption(
    val key: String = "",
    val title: String,
    val description: String,
    val isToggle: Boolean = false,
    val valueText: String = ""
)

@Composable
fun SettingsScreen(onEditLogin: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("derin_iptv_prefs", Context.MODE_PRIVATE) }
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    val categories = listOf(
        "Genel", "Catch-Up (TV Arşivi)", "Görünüm", "Kanallar", "Rehber",
        "Filmler ve Diziler", "Oynatma", "Altyazılar",
        "Uzaktan kumanda", "Ebeveyn kontrolü", "Yedekleme ve paylaşma", "Gelişmiş"
    )
    var selectedCategory by remember { mutableStateOf("Genel") }

    val settingsMap = remember {
        mapOf(
            "Genel" to listOf(
                SettingOption("edit_login", "Oynatma listeleri", "Xtream Codes hesabını düzenle veya değiştir", valueText = "Düzenle >"),
                SettingOption("startup_list", "Açılış listesi", "Uygulamanın hangi listeyle açılacağı", valueText = "Tüm kanallar >"),
                SettingOption("split_vod", "Filmleri ve dizileri ayır", "Ana ekranda bir yerine iki kutucuk", isToggle = true),
                SettingOption("continue_last", "Son kanalla devam et", "Uygulama başlatıldığında en son izlenen kanalı aç", isToggle = true)
            ),
            "Catch-Up (TV Arşivi)" to listOf(
                SettingOption("catchup_enabled", "Catch-Up (Geri Sarma) Özelliği", "Destekleyen kanallarda geçmiş yayınları izle", isToggle = true),
                SettingOption("catchup_badge", "Kanal listesinde arşiv ikonu göster", "Catch-Up destekli kanalların yanında ⏪ işareti göster", isToggle = true),
                SettingOption("catchup_days", "Geçmiş yayın gün sınırı", "Sağlayıcı arşivinden çekilecek maksimum gün", valueText = "7 gün >"),
                SettingOption("catchup_format", "Arşiv yayın formatı", "Timeshift akış uzantısı (HLS / MPEG-TS)", valueText = "m3u8 >")
            ),
            "Görünüm" to listOf(
                SettingOption("theme", "Tema", "Uygulama genelinde kullanılan renk", valueText = "Derin Lacivert >"),
                SettingOption("text_size", "Metin boyutu", "Listelerdeki kelimelerin büyüklüğü", valueText = "Normal >"),
                SettingOption("channel_numbers", "Kanal listesinde numaralar", "Her kanal adının önündeki numara", isToggle = true)
            ),
            "Kanallar" to listOf(
                SettingOption("sort_channels", "Kanalları sırala", "Sağlayıcı sırası, kanal numarası veya A'dan Z'ye", valueText = "Kanal numarası >"),
                SettingOption("hide_empty", "Boş grupları gizle", "İçinde kanal bulunmayan grupları gizle", isToggle = true)
            ),
            "Rehber" to listOf(
                SettingOption("epg_enabled", "Program rehberi (EPG)", "İndir ve şimdiki/sonrakini göster", isToggle = true),
                SettingOption("epg_cache", "Rehber belleği", "Mi Stick RAM koruması için önbellek boyutu", valueText = "Normal >"),
                SettingOption("epg_days", "Kaçırılan yayın günleri", "Sağlayıcınıza bağlıdır", valueText = "7 gün >")
            ),
            "Filmler ve Diziler" to listOf(
                SettingOption("poster_quality", "Afiş kalitesi", "Düşük olan Mi Stick'te daha hızlı ve hafiftir", valueText = "Orta >"),
                SettingOption("next_countdown", "Sıradaki geri sayımı", "Sonraki bölüm başlamadan önceki saniye", valueText = "8 sn >")
            ),
            "Oynatma" to listOf(
                SettingOption("aspect_ratio", "Görüntü boyutu", "Videonun ekranı nasıl dolduracağı", valueText = "Doldur (kırp) >"),
                SettingOption("data_saver", "Veri tasarrufu", "Düşük kaliteli akışları tercih et", isToggle = true),
                SettingOption("fullscreen_num", "Tam ekranda kanal numarası", "Bilgi çubuğunda CH ve numara göster", isToggle = true)
            ),
            "Altyazılar" to listOf(
                SettingOption("sub_size", "Altyazı boyutu", "Resmin üzerinde altyazıların büyüklüğü", valueText = "%100 >"),
                SettingOption("sub_lang", "Tercih edilen altyazı dili", "Altyazıların açıldığı dil", valueText = "Türkçe >")
            ),
            "Uzaktan kumanda" to listOf(
                SettingOption("remote_ch", "Kanal değiştirme", "Tam ekranken yukarı ve aşağı tuşları", isToggle = true),
                SettingOption("remote_ok", "OK'a basılı tut", "Uzun basma kısayolu", valueText = "Menü >"),
                SettingOption("remote_back", "Geri tam ekrana döner", "Her ekrandan oynatılana dön", isToggle = true)
            ),
            "Ebeveyn kontrolü" to listOf(
                SettingOption("parental_lock", "Ebeveyn kontrolü", "Yetişkin kanallarını PIN koduyla gizle", isToggle = true),
                SettingOption("parental_pin", "PIN kodunu değiştir", "4 haneli güvenlik şifresi belirle", valueText = "Ayarlanmadı >")
            ),
            "Yedekleme ve paylaşma" to listOf(
                SettingOption("backup", "Yerel ağ yedeği", "Aynı Wi-Fi üzerinden yedek al", valueText = "Başlat >")
            ),
            "Gelişmiş" to listOf(
                SettingOption("buffer", "Arabellek (Buffer)", "Küçük hızlı geçer, büyük daha istikrarlıdır", valueText = "Otomatik >"),
                SettingOption("auto_reconnect", "Canlı TV'yi yeniden bağla", "Kesilen kanalı otomatik yeniden dene", isToggle = true),
                SettingOption("reload_sec", "Donan kanalı yeniden yükle", "Bu kadar süre takıldıktan sonra", valueText = "10 sn >"),
                SettingOption("version", "Sürüm Bilgisi", "Derin İptv Player Pro 2026", valueText = "v2026.1.0")
            )
        )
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
            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(categories) { category ->
                    var isFocused by remember { mutableStateOf(false) }
                    val isSelected = selectedCategory == category

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = when {
                                    isFocused -> FocusedBlue
                                    isSelected -> CardDarkBlue
                                    else -> Color.Transparent
                                },
                                shape = RoundedCornerShape(8.dp)
                            )
                            .onFocusChanged { isFocused = it.isFocused; if (it.isFocused) selectedCategory = category }
                            .focusable()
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
                items(currentOptions) { opt ->
                    var isFocused by remember { mutableStateOf(false) }
                    var toggleState by remember {
                        mutableStateOf(prefs.getBoolean(opt.key, true))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isFocused) FocusedBlue else CardDarkBlue.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                            .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                            .onFocusChanged { isFocused = it.isFocused }
                            .focusable()
                            .clickable {
                                if (opt.key == "edit_login") {
                                    onEditLogin()
                                } else if (opt.isToggle) {
                                    toggleState = !toggleState
                                    prefs.edit().putBoolean(opt.key, toggleState).apply()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(opt.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(opt.description, color = Color(0xFF94A3B8), fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (opt.isToggle) {
                            Switch(
                                checked = toggleState,
                                onCheckedChange = {
                                    toggleState = it
                                    prefs.edit().putBoolean(opt.key, it).apply()
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AquaAccent)
                            )
                        } else {
                            Text(opt.valueText, color = AquaAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

