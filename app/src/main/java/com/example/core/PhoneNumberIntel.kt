package com.example.core

/**
 * Real ITU-T E.164 country calling code and mobile network operator prefix intelligence.
 * Never fabricates personal names — strictly derives verifiable carrier/region labels from
 * real numbering-plan prefixes (e.g. Tanzania TCRA, Kenya CA, Uganda UCC, and global E.164 codes).
 */
data class PhoneCarrierIntel(
    val countryName: String,
    val carrierName: String,
    val formattedSummary: String
)

object PhoneNumberIntel {

    fun resolve(rawPhone: String): PhoneCarrierIntel? {
        val trimmed = rawPhone.trim()
        if (trimmed.isBlank() || trimmed.startsWith("*") || trimmed.startsWith("#")) return null
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 7) return null

        // Check Tanzania (+255 or local 06x / 07x 10-digit mobile numbers)
        val tzLocal9: String? = when {
            digits.startsWith("255") && digits.length >= 12 -> digits.substring(3, 12)
            digits.startsWith("0") && digits.length == 10 && (digits[1] == '6' || digits[1] == '7') -> digits.substring(1)
            else -> null
        }
        if (tzLocal9 != null) {
            val carrier = resolveTanzaniaCarrier(tzLocal9)
            if (carrier != null) {
                return PhoneCarrierIntel(
                    countryName = "Tanzania",
                    carrierName = carrier,
                    formattedSummary = "$carrier • Tanzania"
                )
            }
            if (digits.startsWith("255")) {
                return PhoneCarrierIntel(
                    countryName = "Tanzania",
                    carrierName = "Mobile/Fixed",
                    formattedSummary = "Tanzania (+255)"
                )
            }
        }

        // Kenya (+254)
        if (digits.startsWith("254") && digits.length >= 12) {
            val keLocal = digits.substring(3, 12)
            val carrier = resolveKenyaCarrier(keLocal)
            return PhoneCarrierIntel(
                countryName = "Kenya",
                carrierName = carrier,
                formattedSummary = "$carrier • Kenya"
            )
        }

        // Uganda (+256)
        if (digits.startsWith("256") && digits.length >= 12) {
            val ugLocal = digits.substring(3, 12)
            val carrier = resolveUgandaCarrier(ugLocal)
            return PhoneCarrierIntel(
                countryName = "Uganda",
                carrierName = carrier,
                formattedSummary = "$carrier • Uganda"
            )
        }

        // International E.164 prefix matching when prefixed with '+' or '00' or >= 11 digits
        val intlDigits = when {
            trimmed.startsWith("+") -> digits
            trimmed.startsWith("00") && digits.length > 4 -> digits.drop(2)
            digits.length >= 11 -> digits
            else -> return null
        }

        val country = matchInternationalCountry(intlDigits) ?: return null
        return PhoneCarrierIntel(
            countryName = country.first,
            carrierName = country.second,
            formattedSummary = "${country.first} (${country.second})"
        )
    }

    private fun resolveTanzaniaCarrier(local9: String): String? {
        if (local9.length < 3) return null
        val p2 = local9.take(2)
        val p3 = local9.take(3)
        return when {
            p2 in setOf("74", "75", "76") -> "Vodacom"
            p2 in setOf("68", "69", "78", "79") -> "Airtel"
            p2 in setOf("65", "67", "71") -> "Yas (Tigo)"
            p2 in setOf("61", "62") -> "Halotel"
            p2 == "73" -> "TTCL"
            p2 == "77" -> "Zantel"
            p3 == "630" || p3 == "631" -> "Smile"
            else -> null
        }
    }

    private fun resolveKenyaCarrier(local9: String): String {
        val p2 = local9.take(2)
        val p3 = local9.take(3)
        return when {
            p2 == "70" || p2 == "71" || p2 == "72" || p2 == "79" ||
                p3 in setOf("740", "741", "742", "743", "745", "746", "748", "757", "758", "759", "768", "769") ||
                p2 == "11" -> "Safaricom"
            p2 == "73" || p2 == "78" || p3 in setOf("750", "751", "752", "753", "754", "755", "756", "762") ||
                p2 == "10" -> "Airtel KE"
            p2 == "77" -> "Telkom KE"
            p3 == "763" || p3 == "764" || p3 == "765" || p3 == "766" -> "Equitel"
            else -> "Kenya Mobile"
        }
    }

    private fun resolveUgandaCarrier(local9: String): String {
        val p2 = local9.take(2)
        return when (p2) {
            "77", "78", "76", "39" -> "MTN UG"
            "70", "75", "74" -> "Airtel UG"
            "79" -> "Lycamobile UG"
            else -> "Uganda Mobile"
        }
    }

    private fun matchInternationalCountry(intlDigits: String): Pair<String, String>? {
        val threeDigit = mapOf(
            "255" to ("Tanzania" to "+255"),
            "254" to ("Kenya" to "+254"),
            "256" to ("Uganda" to "+256"),
            "250" to ("Rwanda" to "+250"),
            "257" to ("Burundi" to "+257"),
            "243" to ("DR Congo" to "+243"),
            "260" to ("Zambia" to "+260"),
            "265" to ("Malawi" to "+265"),
            "258" to ("Mozambique" to "+258"),
            "251" to ("Ethiopia" to "+251"),
            "252" to ("Somalia" to "+252"),
            "211" to ("South Sudan" to "+211"),
            "234" to ("Nigeria" to "+234"),
            "233" to ("Ghana" to "+233"),
            "263" to ("Zimbabwe" to "+263"),
            "971" to ("UAE" to "+971"),
            "966" to ("Saudi Arabia" to "+966"),
            "968" to ("Oman" to "+968"),
            "974" to ("Qatar" to "+974")
        )
        if (intlDigits.length >= 3) {
            threeDigit[intlDigits.take(3)]?.let { return it }
        }
        val twoDigit = mapOf(
            "27" to ("South Africa" to "+27"),
            "20" to ("Egypt" to "+20"),
            "44" to ("United Kingdom" to "+44"),
            "49" to ("Germany" to "+49"),
            "33" to ("France" to "+33"),
            "39" to ("Italy" to "+39"),
            "31" to ("Netherlands" to "+31"),
            "91" to ("India" to "+91"),
            "86" to ("China" to "+86"),
            "90" to ("Turkey" to "+90"),
            "61" to ("Australia" to "+61")
        )
        if (intlDigits.length >= 2) {
            twoDigit[intlDigits.take(2)]?.let { return it }
        }
        if (intlDigits.startsWith("1") && intlDigits.length == 11) {
            return "USA / Canada" to "+1"
        }
        return null
    }
}
