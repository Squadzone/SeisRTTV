package com.example.seisrttv.data.model

/**
 * Representasi server SeedLink publik utama yang terkurasi (tanpa server Raspberry Shake).
 */
data class PublicSeedLinkServer(
    val id: String,
    val name: String,
    val host: String,
    val defaultPort: Int,
    val regionId: String,
    val regionEn: String
) {
    fun regionFor(language: AppLanguage): String = when (language) {
        AppLanguage.INDONESIAN -> regionId
        AppLanguage.ENGLISH -> regionEn
    }
}

/**
 * Hasil pembaruan state pilihan host/port di tab konfigurasi Server.
 */
data class ServerHostSelectionState(
    val host: String,
    val portText: String,
    val isManualMode: Boolean
)

/**
 * Daftar server SeedLink publik utama terverifikasi (GEOFON, EarthScope, ORFEUS, USGS, RESIF, ETHZ).
 * Server Raspberry Shake dikecualikan secara eksplisit sesuai kebijakan aplikasi.
 */
object PublicSeedLinkCatalog {
    val servers: List<PublicSeedLinkServer> = listOf(
        PublicSeedLinkServer(
            id = "geofon",
            name = "GEOFON (GFZ Potsdam)",
            host = "geofon.gfz-potsdam.de",
            defaultPort = 18000,
            regionId = "Global / Jerman",
            regionEn = "Global / Germany"
        ),
        PublicSeedLinkServer(
            id = "earthscope",
            name = "EarthScope (ex-IRIS DMC)",
            host = "rtserve.earthscope.org",
            defaultPort = 18000,
            regionId = "Global / Amerika Serikat",
            regionEn = "Global / United States"
        ),
        PublicSeedLinkServer(
            id = "orfeus",
            name = "ORFEUS / EIDA",
            host = "eida.orfeus-eu.org",
            defaultPort = 18000,
            regionId = "Eropa Terintegrasi",
            regionEn = "European Integrated Archive"
        ),
        PublicSeedLinkServer(
            id = "usgs",
            name = "USGS (CWB Public)",
            host = "cwbpub.cr.usgs.gov",
            defaultPort = 18000,
            regionId = "Amerika Serikat / Global",
            regionEn = "United States / Global"
        ),
        PublicSeedLinkServer(
            id = "resif",
            name = "RESIF / Epos-France",
            host = "rtserve.resif.fr",
            defaultPort = 18000,
            regionId = "Prancis & Global",
            regionEn = "France & Global"
        ),
        PublicSeedLinkServer(
            id = "ethz",
            name = "SED ETH Zurich",
            host = "seedlink.ethz.ch",
            defaultPort = 18000,
            regionId = "Swiss & Alpen",
            regionEn = "Switzerland & Alps"
        )
    )

    fun findMatchingServer(host: String): PublicSeedLinkServer? {
        val clean = host.trim()
        if (clean.isEmpty()) return null
        return servers.firstOrNull { it.host.equals(clean, ignoreCase = true) }
    }

    fun resolveInitialManualMode(currentHost: String): Boolean {
        val clean = currentHost.trim()
        return clean.isNotEmpty() && findMatchingServer(clean) == null
    }

    fun selectPreset(preset: PublicSeedLinkServer): ServerHostSelectionState {
        return ServerHostSelectionState(
            host = preset.host,
            portText = preset.defaultPort.toString(),
            isManualMode = false
        )
    }

    fun selectManualMode(currentHost: String, currentPortText: String): ServerHostSelectionState {
        return ServerHostSelectionState(
            host = currentHost,
            portText = currentPortText,
            isManualMode = true
        )
    }
}
