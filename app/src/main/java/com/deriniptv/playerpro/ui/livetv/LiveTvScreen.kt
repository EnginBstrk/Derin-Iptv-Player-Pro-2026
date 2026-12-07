        // Cep Telefonu İçin Dokunmatik Kontrol Butonu (Mi Stick'te kumanda ile de odaklanabilir)
        if (!showRightDrawer) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(Color(0xAA0F172A), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(8.dp))
                    .clickable { showRightDrawer = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (isFullscreen) "☰ Menü / Çıkış" else "☰ Seçenekler",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (showRightDrawer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000)) // Arka plana dokununca menüyü kapatma desteği
                    .clickable { showRightDrawer = false },
                contentAlignment = Alignment.CenterEnd
            ) {
                PlayerRightDrawer(
                    headerTitle = selectedChannel?.name ?: "Kanal Seçenekleri",
                    headerSubtitle = "Kanal ${selectedChannel?.number ?: 0} • Derin İptv Pro",
                    items = listOf(
                        DrawerMenuItem.FULLSCREEN, DrawerMenuItem.RELOAD_STREAM, DrawerMenuItem.AUDIO_TRACK,
                        DrawerMenuItem.SUBTITLES, DrawerMenuItem.CATCHUP_GUIDE, DrawerMenuItem.ADD_FAVORITE,
                        DrawerMenuItem.CHANGE_CHANNEL_NO, DrawerMenuItem.LOCK_PIN
                    ),
                    onSelect = { item: DrawerMenuItem ->
                        when (item) {
                            DrawerMenuItem.FULLSCREEN -> {
                                isFullscreen = !isFullscreen
                                showRightDrawer = false
                            }
                            DrawerMenuItem.RELOAD_STREAM -> {
                                exoPlayer.prepare()
                                showRightDrawer = false
                            }
                            else -> {
                                showRightDrawer = false
                            }
                        }
                    }
                )
            }
        }
    }
}
