package com.github.aw00987.tokyosandwich.weather.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Finds places in Japan by address, station or name, with the device's own geocoder (no API key needed). */
class PlaceSearch(context: Context) {
    private val geocoder = Geocoder(context.applicationContext, Locale.JAPAN)

    /** Throws [IOException] when the device cannot search (no geocoder, no network). */
    suspend fun find(query: String): List<FoundPlace> {
        if (!Geocoder.isPresent()) throw IOException("No geocoder")
        return addresses(query)
            .filter { it.hasLatitude() && it.hasLongitude() }
            .map { FoundPlace(label(it), it.latitude, it.longitude) }
            .distinctBy { it.address }
    }

    private suspend fun addresses(query: String): List<Address> =
        suspendCancellableCoroutine { continuation ->
            geocoder.getFromLocationName(
                query, MAX_RESULTS, SOUTH, WEST, NORTH, EAST,
                object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses)
                    }

                    override fun onError(errorMessage: String?) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(IOException(errorMessage))
                        }
                    }
                },
            )
        }

    private fun label(address: Address): String =
        address.getAddressLine(0)?.let(::shortAddress)?.takeIf { it.isNotBlank() }
            ?: address.featureName
            ?: "%.4f, %.4f".format(Locale.ROOT, address.latitude, address.longitude)

    companion object {
        private const val MAX_RESULTS = 5

        // A box around Japan.
        private const val SOUTH = 20.0
        private const val WEST = 122.0
        private const val NORTH = 46.0
        private const val EAST = 154.0

        /** A Japanese address line without the country and the postal code in front. */
        internal fun shortAddress(line: String): String =
            line.replace(Regex("^日本[、,]?\\s*"), "")
                .replace(Regex("^〒?\\d{3}-?\\d{4}\\s*"), "")
                .trim()
    }
}
