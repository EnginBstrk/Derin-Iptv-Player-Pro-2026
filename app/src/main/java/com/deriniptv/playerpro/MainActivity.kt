            LaunchedEffect(serverUrl, username, password) {
                if (serverUrl.isNotBlank() && username.isNotBlank()) {
                    try {
                        var cleanUrl = serverUrl.trim()
                        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                            cleanUrl = "http://$cleanUrl"
                        }
                        if (!cleanUrl.endsWith("/")) {
                            cleanUrl = "$cleanUrl/"
                        }

                        val repo = XtreamRepository(cleanUrl)
                        val u = username.trim()
                        val p = password.trim()

                        // 1. ÖNCE DOĞRUDAN CANLI KANALLARI ÇEK (Engellenmemek için ilk istek bu olmalı)
                        val chResult = withContext(Dispatchers.IO) { repo.fetchLiveChannels(u, p) }
                        chResult.onSuccess { liveChannels = it }

                        // 2. Ardından Canlı TV Kategorilerini çek
                        delay(500)
                        withContext(Dispatchers.IO) { repo.fetchLiveCategories(u, p) }
                            .onSuccess { liveCategories = it }

                        // 3. Filmler ve Kategorileri
                        delay(500)
                        withContext(Dispatchers.IO) { repo.fetchMovies(u, p) }
                            .onSuccess { movies = it }
                        delay(500)
                        withContext(Dispatchers.IO) { repo.fetchVodCategories(u, p) }
                            .onSuccess { vodCategories = it }

                        // 4. Diziler ve Kategorileri
                        delay(500)
                        withContext(Dispatchers.IO) { repo.fetchSeries(u, p) }
                            .onSuccess { series = it }
                        delay(500)
                        withContext(Dispatchers.IO) { repo.fetchSeriesCategories(u, p) }
                            .onSuccess { seriesCategories = it }

                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
