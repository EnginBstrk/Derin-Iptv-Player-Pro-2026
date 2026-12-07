package com.deriniptv.playerpro.ui.settings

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deriniptv.playerpro.ui.theme.*

data class SettingOption(
    val title: String,
    val description: String,
    val isToggle: Boolean = false,
    val valueText: String = ""
)

@Composable
fun SettingsScreen(onEditLogin: () -> Unit, onBack: () -> Unit) {
    val categories = listOf(
        "Genel", "Görünüm", "Kanallar", "Rehber",
        "Filmler ve Diziler", "Oynatma", "Altyazılar",
        "Uzaktan kumanda", "Ebeveyn kontrolü", "Yedekleme ve paylaşma", "Gelişmiş"
    )
    var selectedCategory by remember { mutableStateOf("Genel") }

    val settingsMap = remember {
        mapOf(
            "Genel" to listOf(
                SettingOption("Oynatma listeleri", "Xtream Codes hesabını düzenle veya değiştir", valueText = "derin >"),
                SettingOption("Açılış listesi", "Uygulamanın hangi listeyle açılacağı", valueText = "Tüm kanallar >"),
                SettingOption("Filmleri ve dizileri ayır", "Ana ekranda bir yerine iki kutucuk", isToggle = true),
                SettingOption("Son kanalla devam et", "Uygulama başlatıldığında en son izlenen kanalı aç", isToggle = true)
            ),
            "Görünüm" to listOf(
                SettingOption("Tema", "Uygulama genelinde kullanılan renk", valueText = "Derin Lacivert >"),
                SettingOption("Metin boyutu", "Listelerdeki kelimelerin büyüklüğü", valueText = "Normal >"),
                SettingOption("Kanal listesinde numaralar", "Her kanal adının önündeki numara", isToggle = true)
            ),
            "Kanallar" to listOf(
                SettingOption("Kanalları sırala", "Sağlayıcı sırası, kanal numarası veya A'dan Z'ye", valueText = "Kanal numarası >"),
                SettingOption("Boş grupları gizle", "İçinde kanal bulunmayan grupları gizle", isToggle = true)
            ),
            "Rehber" to listOf(
                SettingOption("Program rehberi (EPG)", "İndir ve şimdiki/sonrakini göster", isToggle = true),
                SettingOption("Rehber belleği", "Mi Stick RAM koruması için önbellek boyutu", valueText = "Normal >"),
                SettingOption("Kaçırılan yayın günleri", "Sağlayıcınıza bağlıdır", valueText = "14 gün >")
            ),
            "Filmler ve Diziler" to listOf(
                SettingOption("Afiş kalitesi", "Düşük olan Mi Stick'te daha hızlı ve hafiftir", valueText = "Orta >"),
                SettingOption("Sıradaki geri sayımı", "Sonraki bölüm başlamadan önceki saniye", valueText = "8 sn >")
            ),
            "Oynatma" to listOf(
                SettingOption("Görüntü boyutu", "Videonun ekranı nasıl dolduracağı", valueText = "Doldur (kırp) >"),
                SettingOption("Veri tasarrufu", "Düşük kaliteli akışları tercih et", isToggle = true),
                SettingOption("Tam ekranda kanal numarası", "Bilgi çubuğunda CH ve numara göster", isToggle = true)
            ),
            "Altyazılar" to listOf(
                SettingOption("Altyazı boyutu", "Resmin üzerinde altyazıların büyüklüğü", valueText = "%100 >"),
                SettingOption("Tercih edilen altyazı dili", "Altyazıların açıldığı dil", valueText = "Türkçe >")
            ),
            "Uzaktan kumanda" to listOf(
                SettingOption("Kanal değiştirme", "Tam ekranken yukarı ve aşağı tuşları", isToggle = true),
                SettingOption("OK'a basılı tut", "Uzun basma kısayolu", valueText = "Menü >"),
                SettingOption("Geri tam ekrana döner", "Her ekrandan oynatılana dön", isToggle = true)
            ),
            "Ebeveyn kontrolü" to listOf(
                SettingOption("Ebeveyn kontrolü", "Yetişkin kanallarını PIN koduyla gizle", isToggle = true),
                SettingOption("PIN kodunu değiştir", "4 haneli güvenlik şifresi belirle", valueText = "Ayarlanmadı >")
            ),
            "Yedekleme ve paylaşma" to listOf(
                SettingOption("Yerel ağ yedeği", "Aynı Wi-Fi üzerinden yedek al", valueText = "Başlat >")
            ),
            "Gelişmiş" to listOf(
                SettingOption("Arabellek (Buffer)", "Küçük hızlı geçer, büyük daha istikrarlıdır", valueText = "Otomatik >"),
                SettingOption("Canlı TV'yi yeniden bağla", "Kesilen kanalı otomatik yeniden dene", isToggle = true),
                SettingOption("Donan kanalı yeniden yükle", "Bu kadar süre takıldıktan sonra", valueText = "10 sn >"),
                SettingOption("Sürüm Bilgisi", "Derin İptv Player Pro 2026", valueText = "v2026.1.0")
            )
        )
    }

    Row(modifier = Modifier.fillMaxSize().background(MainBackgroundGradient).padding(28.dp)) {
        Column(modifier = Modifier.weight(0.32f).fillMaxHeight()) {
            Text("DERİN IPTV PRO 2026", color = AquaAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Ayarlar", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))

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
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(category, color = Color.White, fontSize = 16.sp, fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(24.dp))

        Column(modifier = Modifier.weight(0.68f).fillMaxHeight()) {
            Text(selectedCategory, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))

            val currentOptions = settingsMap[selectedCategory] ?: emptyList()
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(currentOptions) { opt ->
                    var isFocused by remember { mutableStateOf(false) }
                    var toggleState by remember { mutableStateOf(true) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isFocused) FocusedBlue else CardDarkBlue.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                            .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                            .onFocusChanged { isFocused = it.isFocused }
                            .focusable()
                            .clickable {
                                if (opt.title == "Oynatma listeleri") onEditLogin()
                                else if (opt.isToggle) toggleState = !toggleState
                            }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(opt.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(opt.description, color = if (isFocused) Color(0xFFE0F2FE) else TextSecondary, fontSize = 13.sp)
                        }
                        if (opt.isToggle) {
                            Switch(
                                checked = toggleState,
                                onCheckedChange = { toggleState = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AquaAccent)
                            )
                        } else {
                            Text(opt.valueText, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
