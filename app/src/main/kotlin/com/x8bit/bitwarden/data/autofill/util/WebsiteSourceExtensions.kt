package com.x8bit.bitwarden.data.autofill.util

import com.x8bit.bitwarden.data.autofill.accessibility.util.getSupportedBrowserOrNull

/**
 * Browsers that are not part of the accessibility browser list.
 */
private val ADDITIONAL_BROWSER_PACKAGES: Set<String> = setOf(
    "ai.perplexity.comet",
    "com.google.android.captiveportallogin",
    "com.heytap.browser",
    "com.netskope.browser",
    "com.norton.neo",
    "com.talonsec.intune.talon",
    "com.talonsec.talon",
    "com.talonsec.talon_beta",
    "com.wsapp.browser",
    "com.yandex.browser.alpha",
    "com.yandex.browser.beta",
    "com.yandex.browser.broteam",
    "com.yandex.browser.canary",
    "com.yandex.browser.corp",
    "com.zoho.primeum.stable",
    "cz.seznam.sbrowser",
    "eu.weblibre.gecko",
    "eu.weblibre.gecko.alpha",
    "io.github.jqssun.helium",
    "io.island.Island",
    "io.island.IslandBeta",
    "io.island.IslandCanary",
    "io.island.IslandDev",
    "io.island.island.beta.intune",
    "io.island.island.canary.intune",
    "io.island.island.dev.intune",
    "io.island.island.intune",
    "net.quetta.browser",
    "net.waterfox.android.release",
    "org.calyxos.chromium",
)

/**
 * Whether the website reported by the app with this package name can be used for autofill. Only
 * known browsers qualify, all other apps are matched by their package name.
 */
fun String.isWebsiteSource(): Boolean =
    getSupportedBrowserOrNull() != null || this in ADDITIONAL_BROWSER_PACKAGES
