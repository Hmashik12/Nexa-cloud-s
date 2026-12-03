package com.hmashik.nexacloud.domain.model

data class CountryCode(
    val iso: String,
    val name: String,
    val dialCode: String,
    val flagEmoji: String
)

object CountryCodes {
    val all: List<CountryCode> = listOf(
        CountryCode("BD", "Bangladesh", "+880", "🇧🇩"),
        CountryCode("US", "United States", "+1", "🇺🇸"),
        CountryCode("GB", "United Kingdom", "+44", "🇬🇧"),
        CountryCode("IN", "India", "+91", "🇮🇳"),
        CountryCode("CA", "Canada", "+1", "🇨🇦"),
        CountryCode("AU", "Australia", "+61", "🇦🇺"),
        CountryCode("DE", "Germany", "+49", "🇩🇪"),
        CountryCode("FR", "France", "+33", "🇫🇷"),
        CountryCode("IT", "Italy", "+39", "🇮🇹"),
        CountryCode("ES", "Spain", "+34", "🇪🇸"),
        CountryCode("NL", "Netherlands", "+31", "🇳🇱"),
        CountryCode("SE", "Sweden", "+46", "🇸🇪"),
        CountryCode("NO", "Norway", "+47", "🇳🇴"),
        CountryCode("CH", "Switzerland", "+41", "🇨🇭"),
        CountryCode("AE", "United Arab Emirates", "+971", "🇦🇪"),
        CountryCode("SA", "Saudi Arabia", "+966", "🇸🇦"),
        CountryCode("QA", "Qatar", "+974", "🇶🇦"),
        CountryCode("SG", "Singapore", "+65", "🇸🇬"),
        CountryCode("MY", "Malaysia", "+60", "🇲🇾"),
        CountryCode("ID", "Indonesia", "+62", "🇮🇩"),
        CountryCode("PK", "Pakistan", "+92", "🇵🇰"),
        CountryCode("JP", "Japan", "+81", "🇯🇵"),
        CountryCode("KR", "South Korea", "+82", "🇰🇷"),
        CountryCode("BR", "Brazil", "+55", "🇧🇷"),
        CountryCode("MX", "Mexico", "+52", "🇲🇽"),
        CountryCode("TR", "Turkey", "+90", "🇹🇷"),
        CountryCode("PL", "Poland", "+48", "🇵🇱"),
        CountryCode("UA", "Ukraine", "+380", "🇺🇦"),
        CountryCode("ZA", "South Africa", "+27", "🇿🇦"),
        CountryCode("NG", "Nigeria", "+234", "🇳🇬"),
        CountryCode("EG", "Egypt", "+20", "🇪🇬"),
        CountryCode("PH", "Philippines", "+63", "🇵🇭"),
        CountryCode("TH", "Thailand", "+66", "🇹🇭"),
        CountryCode("VN", "Vietnam", "+84", "🇻🇳"),
        CountryCode("NZ", "New Zealand", "+64", "🇳🇿"),
        CountryCode("IE", "Ireland", "+353", "🇮🇪")
    )

    fun detectCountry(context: android.content.Context): CountryCode {
        val tm = runCatching {
            context.getSystemService(android.content.Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
        }.getOrNull()
        val isoCandidates = listOfNotNull(
            tm?.networkCountryIso?.takeIf { it.isNotBlank() },
            tm?.simCountryIso?.takeIf { it.isNotBlank() },
            java.util.Locale.getDefault().country.takeIf { it.isNotBlank() }
        )
        for (iso in isoCandidates) {
            val matched = all.firstOrNull { it.iso.equals(iso.trim(), ignoreCase = true) }
            if (matched != null) return matched
        }
        return all.first()
    }

    fun splitPhoneHint(fullE164: String, fallback: CountryCode): Pair<CountryCode, String> {
        val cleaned = fullE164.trim().replace(" ", "")
        if (!cleaned.startsWith("+")) return fallback to cleaned.filter { it.isDigit() }
        val matched = all
            .sortedByDescending { it.dialCode.length }
            .firstOrNull { cleaned.startsWith(it.dialCode) }
        return if (matched != null) {
            matched to cleaned.removePrefix(matched.dialCode).filter { it.isDigit() }
        } else {
            fallback to cleaned.filter { it.isDigit() }
        }
    }
}
