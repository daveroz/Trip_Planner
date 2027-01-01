package app.tripplanner.model

/** An airline and its typical fees in dollars, on a short flight and a long one: a seat, one with more room, a first and a second checked bag, a cabin bag. */
class Airline(val id: String, val name: String, val code: String, val low: Boolean, val home: String, val seat: Fee, val extra: Fee, val bag1: Fee, val bag2: Fee, val cabin: Fee) { val longHaul get() = seat.long > 0 }
class Fee(val short: Double, val long: Double)
class Coin(val code: String, val name: String, val places: Int)
/** What a kind of stay adds to the nights: cleaning once (a share of a night), its fee and taxes (%). */
class Platform(val id: String, val name: String, val cleaning: Double, val service: Double, val tax: Double, val cleaningNote: String, val serviceNote: String, val taxNote: String, val guestNote: String)
/** What a destination adds to a stay: a rate, a city tax a person a night, and the rate visitors from abroad pay where it is another. */
class StayTax(val pct: Double, val note: String, val city: Double = 0.0, val visitors: Double? = null, val visitorNote: String? = null)

/**
 * The planner's reference data, as js/data.js has it; that file says where each figure comes from.
 */
object Data {
    val CURRENCIES = listOf(
        Coin("COP", "Colombian Peso", 0),
        Coin("EUR", "Euro", 2),
        Coin("USD", "US Dollar", 2),
        Coin("GBP", "British Pound", 2),
        Coin("CHF", "Swiss Franc", 2),
        Coin("MXN", "Mexican Peso", 2),
        Coin("BRL", "Brazilian Real", 2),
        Coin("ARS", "Argentine Peso", 0),
        Coin("CLP", "Chilean Peso", 0),
        Coin("PEN", "Peruvian Sol", 2),
        Coin("UYU", "Uruguayan Peso", 0),
        Coin("CRC", "Costa Rican Colón", 0),
        Coin("DOP", "Dominican Peso", 0),
        Coin("PAB", "Panamanian Balboa", 2),
        Coin("GTQ", "Guatemalan Quetzal", 2),
        Coin("BOB", "Bolivian Boliviano", 2),
        Coin("PYG", "Paraguayan Guaraní", 0),
        Coin("CAD", "Canadian Dollar", 2),
        Coin("AUD", "Australian Dollar", 2),
        Coin("NZD", "New Zealand Dollar", 2),
        Coin("JPY", "Japanese Yen", 0),
        Coin("CNY", "Chinese Yuan", 2),
        Coin("KRW", "South Korean Won", 0),
        Coin("INR", "Indian Rupee", 0),
        Coin("THB", "Thai Baht", 0),
        Coin("SGD", "Singapore Dollar", 2),
        Coin("HKD", "Hong Kong Dollar", 2),
        Coin("IDR", "Indonesian Rupiah", 0),
        Coin("MYR", "Malaysian Ringgit", 2),
        Coin("PHP", "Philippine Peso", 0),
        Coin("AED", "UAE Dirham", 2),
        Coin("SAR", "Saudi Riyal", 2),
        Coin("TRY", "Turkish Lira", 0),
        Coin("ILS", "Israeli New Shekel", 2),
        Coin("EGP", "Egyptian Pound", 0),
        Coin("ZAR", "South African Rand", 2),
        Coin("SEK", "Swedish Krona", 0),
        Coin("NOK", "Norwegian Krone", 0),
        Coin("DKK", "Danish Krone", 0),
        Coin("ISK", "Icelandic Króna", 0),
        Coin("PLN", "Polish Złoty", 2),
        Coin("CZK", "Czech Koruna", 0),
        Coin("HUF", "Hungarian Forint", 0),
        Coin("RON", "Romanian Leu", 2),
        Coin("BGN", "Bulgarian Lev", 2),
    )
    val CURRENCY = CURRENCIES.associateBy { it.code }
    fun places(code: String) = CURRENCY[code]?.places ?: 2

    /** Until the first live answer: pesos for one of each, and the day they were read. */
    const val SEED_DATE = "2026-12-02"
    val SEED = mapOf(
        "COP" to 1.0, "USD" to 3921.0, "EUR" to 4410.0, "GBP" to 5121.0, "CHF" to 4580.0, "MXN" to 212.0, "BRL" to 726.0, "CAD" to 2841.0,
        "AUD" to 2563.0, "JPY" to 26.1, "PEN" to 1089.0, "CLP" to 4.13, "ARS" to 2.8, "UYU" to 97.0, "DOP" to 62.0, "PAB" to 3921.0,
        "CRC" to 7.8, "GTQ" to 509.0, "AED" to 1067.0, "TRY" to 95.0, "SEK" to 410.0, "NOK" to 385.0, "DKK" to 591.0, "PLN" to 1036.0,
        "CZK" to 178.0, "HUF" to 11.2, "THB" to 118.0, "SGD" to 3020.0, "HKD" to 504.0, "CNY" to 545.0, "KRW" to 2.75, "INR" to 44.5,
        "ZAR" to 222.0, "NZD" to 2296.0, "ILS" to 1180.0, "EGP" to 79.0, "ISK" to 30.5, "RON" to 886.0, "BGN" to 2255.0,
    )

    val AIRLINES = listOf(
        Airline("avianca", "Avianca", "AV", false, "Colombia", Fee(15.0, 45.0), Fee(32.0, 95.0), Fee(40.0, 80.0), Fee(60.0, 120.0), Fee(30.0, 0.0)),
        Airline("latam", "LATAM", "LA", false, "Chile · Brazil", Fee(12.0, 40.0), Fee(28.0, 85.0), Fee(50.0, 70.0), Fee(60.0, 100.0), Fee(25.0, 35.0)),
        Airline("copa", "Copa Airlines", "CM", false, "Panama", Fee(20.0, 30.0), Fee(45.0, 65.0), Fee(40.0, 50.0), Fee(55.0, 75.0), Fee(0.0, 0.0)),
        Airline("aeromexico", "Aeroméxico", "AM", false, "Mexico", Fee(15.0, 40.0), Fee(40.0, 90.0), Fee(35.0, 70.0), Fee(50.0, 100.0), Fee(0.0, 0.0)),
        Airline("arajet", "Arajet", "DM", true, "Dominican Republic", Fee(12.0, 20.0), Fee(25.0, 40.0), Fee(35.0, 50.0), Fee(50.0, 70.0), Fee(30.0, 40.0)),
        Airline("wingo", "Wingo", "P5", true, "Colombia", Fee(8.0, 0.0), Fee(15.0, 0.0), Fee(30.0, 0.0), Fee(45.0, 0.0), Fee(25.0, 0.0)),
        Airline("jetsmart", "JetSMART", "JA", true, "Chile · Colombia", Fee(8.0, 0.0), Fee(15.0, 0.0), Fee(25.0, 0.0), Fee(40.0, 0.0), Fee(20.0, 0.0)),
        Airline("sky", "Sky Airline", "H2", true, "Chile · Peru", Fee(8.0, 12.0), Fee(15.0, 25.0), Fee(25.0, 40.0), Fee(40.0, 55.0), Fee(20.0, 30.0)),
        Airline("volaris", "Volaris", "Y4", true, "Mexico", Fee(10.0, 15.0), Fee(20.0, 30.0), Fee(30.0, 45.0), Fee(45.0, 60.0), Fee(30.0, 40.0)),
        Airline("american", "American Airlines", "AA", false, "United States", Fee(20.0, 50.0), Fee(45.0, 110.0), Fee(50.0, 75.0), Fee(60.0, 100.0), Fee(0.0, 0.0)),
        Airline("united", "United Airlines", "UA", false, "United States", Fee(20.0, 50.0), Fee(45.0, 110.0), Fee(45.0, 75.0), Fee(55.0, 100.0), Fee(0.0, 0.0)),
        Airline("delta", "Delta Air Lines", "DL", false, "United States", Fee(20.0, 50.0), Fee(50.0, 120.0), Fee(45.0, 75.0), Fee(55.0, 100.0), Fee(0.0, 0.0)),
        Airline("jetblue", "JetBlue", "B6", false, "United States", Fee(15.0, 40.0), Fee(40.0, 100.0), Fee(50.0, 70.0), Fee(70.0, 105.0), Fee(0.0, 0.0)),
        Airline("aircanada", "Air Canada", "AC", false, "Canada", Fee(20.0, 45.0), Fee(45.0, 100.0), Fee(45.0, 75.0), Fee(60.0, 100.0), Fee(0.0, 0.0)),
        Airline("iberia", "Iberia", "IB", false, "Spain", Fee(12.0, 45.0), Fee(30.0, 90.0), Fee(28.0, 75.0), Fee(45.0, 120.0), Fee(0.0, 0.0)),
        Airline("aireuropa", "Air Europa", "UX", false, "Spain", Fee(12.0, 40.0), Fee(25.0, 80.0), Fee(30.0, 70.0), Fee(50.0, 110.0), Fee(0.0, 0.0)),
        Airline("airfrance", "Air France", "AF", false, "France", Fee(15.0, 45.0), Fee(35.0, 95.0), Fee(30.0, 75.0), Fee(50.0, 110.0), Fee(20.0, 0.0)),
        Airline("klm", "KLM", "KL", false, "Netherlands", Fee(15.0, 45.0), Fee(35.0, 95.0), Fee(30.0, 75.0), Fee(50.0, 110.0), Fee(20.0, 0.0)),
        Airline("lufthansa", "Lufthansa", "LH", false, "Germany", Fee(12.0, 30.0), Fee(35.0, 100.0), Fee(30.0, 75.0), Fee(50.0, 120.0), Fee(25.0, 0.0)),
        Airline("ba", "British Airways", "BA", false, "United Kingdom", Fee(20.0, 50.0), Fee(45.0, 110.0), Fee(35.0, 75.0), Fee(60.0, 120.0), Fee(0.0, 0.0)),
        Airline("tap", "TAP Air Portugal", "TP", false, "Portugal", Fee(10.0, 40.0), Fee(30.0, 80.0), Fee(30.0, 70.0), Fee(50.0, 110.0), Fee(0.0, 0.0)),
        Airline("turkish", "Turkish Airlines", "TK", false, "Türkiye", Fee(10.0, 30.0), Fee(30.0, 70.0), Fee(0.0, 0.0), Fee(40.0, 90.0), Fee(0.0, 0.0)),
        Airline("vueling", "Vueling", "VY", true, "Spain", Fee(8.0, 0.0), Fee(20.0, 0.0), Fee(25.0, 0.0), Fee(40.0, 0.0), Fee(18.0, 0.0)),
        Airline("ryanair", "Ryanair", "FR", true, "Ireland", Fee(10.0, 0.0), Fee(25.0, 0.0), Fee(40.0, 0.0), Fee(55.0, 0.0), Fee(20.0, 0.0)),
        Airline("easyjet", "easyJet", "U2", true, "United Kingdom", Fee(10.0, 0.0), Fee(25.0, 0.0), Fee(35.0, 0.0), Fee(50.0, 0.0), Fee(18.0, 0.0)),
        Airline("wizz", "Wizz Air", "W6", true, "Hungary", Fee(10.0, 0.0), Fee(25.0, 0.0), Fee(40.0, 0.0), Fee(55.0, 0.0), Fee(25.0, 0.0)),
        Airline("emirates", "Emirates", "EK", false, "United Arab Emirates", Fee(25.0, 45.0), Fee(60.0, 120.0), Fee(0.0, 0.0), Fee(60.0, 110.0), Fee(0.0, 0.0)),
        Airline("qatar", "Qatar Airways", "QR", false, "Qatar", Fee(20.0, 40.0), Fee(60.0, 120.0), Fee(0.0, 0.0), Fee(60.0, 110.0), Fee(0.0, 0.0)),
    )
    /** An airline not listed, its prices typed by you. */
    val OTHER = Fee(0.0, 0.0).let { Airline("custom", "Another airline", "", false, "", it, it, it, it, it) }
    private val BY_ID = (AIRLINES + OTHER).associateBy { it.id }
    fun airline(id: String) = BY_ID[id] ?: AIRLINES[0]

    val STAYS = listOf(
        Platform("airbnb", "Airbnb", 0.4, 0.0, 8.0,
            "Once per stay, about 40% of a night",
            "Airbnb's fee is in the host's price now",
            "Occupancy taxes Airbnb collects",
            "Airbnb's price a night changes with the number of guests you search for"),
        Platform("booking", "Booking.com", 0.15, 0.0, 10.0,
            "Some apartments charge it once, about 15% of a night",
            "No guest fee",
            "VAT and city tax not in the shown price",
            "Rooms are priced for the guests you search for; more people can mean a dearer room"),
        Platform("hotel", "Hotel", 0.0, 0.0, 12.0,
            "Housekeeping is included",
            "No service fee",
            "VAT, sales and city taxes at the desk",
            "A room's price depends on how many people stay in it; more can mean a bigger room"),
    )
    fun platform(id: String) = STAYS.find { it.id == id } ?: STAYS[0]
    /** By the trip's currency, which stands for where it goes. */
    val STAY_TAXES = mapOf(
        "USD" to StayTax(15.0, "Lodging taxes in the US average 15.5%"),
        "PAB" to StayTax(10.0, "Panama's 10% tourism tax"),
        "CAD" to StayTax(16.0, "GST or HST and a city accommodation tax, about 16%"),
        "MXN" to StayTax(19.5, "16% VAT and a state lodging tax of 3% to 6%"),
        "EUR" to StayTax(0.0, "VAT is in the price; cities add a tax a person a night, about €2 to €10", city = 4.0),
        "CHF" to StayTax(0.0, "VAT is in the price; towns add a tax a person a night, about CHF 3", city = 3.0),
        "GBP" to StayTax(0.0, "VAT is in the price"),
        "SEK" to StayTax(0.0, "VAT is in the price"),
        "NOK" to StayTax(0.0, "VAT is in the price"),
        "DKK" to StayTax(0.0, "VAT is in the price"),
        "ISK" to StayTax(0.0, "VAT is in the price"),
        "PLN" to StayTax(0.0, "VAT is in the price"),
        "RON" to StayTax(0.0, "VAT is in the price"),
        "BGN" to StayTax(0.0, "VAT is in the price"),
        "CZK" to StayTax(0.0, "VAT is in the price; Prague adds 50 CZK a person a night", city = 50.0),
        "HUF" to StayTax(4.0, "VAT is in the price; Budapest's tourist tax is 4%"),
        "TRY" to StayTax(2.0, "VAT is in the price; a 2% accommodation tax is added"),
        "JPY" to StayTax(0.0, "Consumption tax is in the price; cities add ¥100 to ¥1,000 a person a night", city = 200.0),
        "AUD" to StayTax(0.0, "GST is in the price"),
        "NZD" to StayTax(0.0, "GST is in the price"),
        "SGD" to StayTax(19.9, "Rates come before the 10% service charge and 9% GST"),
        "COP" to StayTax(19.0, "19% VAT, charged to residents", visitors = 0.0, visitorNote = "No VAT for visitors from abroad"),
        "PEN" to StayTax(18.0, "18% IGV, charged to residents", visitors = 0.0, visitorNote = "No IGV for tourists from abroad"),
        "CLP" to StayTax(19.0, "19% VAT, charged to residents", visitors = 0.0, visitorNote = "No VAT for tourists from abroad paying in dollars"),
        "ARS" to StayTax(21.0, "21% VAT, charged to residents", visitors = 0.0, visitorNote = "Tourists from abroad paying by card get the VAT back"),
        "UYU" to StayTax(10.0, "10% VAT, charged to residents", visitors = 0.0, visitorNote = "Tourists from abroad paying by card get the VAT back"),
        "DOP" to StayTax(28.0, "18% ITBIS and the 10% service charge"),
        "CRC" to StayTax(13.0, "Costa Rica's 13% VAT"),
        "GTQ" to StayTax(22.0, "12% VAT and the 10% tourism tax"),
    )
    /** A price a night covers this many guests; each one past them adds this share of it. */
    const val GUESTS = 2
    const val GUEST_SHARE = 0.1
}
