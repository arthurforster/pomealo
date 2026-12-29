package app.mealie.client.data

import java.util.Locale

/**
 * Words by which the app recognizes durations in recipes. German and English always count, plus the
 * app's language. A new language only needs an entry here. The abbreviations from `duration_…` in
 * the texts have to be among the words, which a test checks. [to] are the words between two numbers
 * of a range. [never] are phrases that only start like a duration, such as the Russian teaspoon "ч.
 * л." next to the hour "ч.".
 */
class TimeWords(
    val days: List<String>,
    val hours: List<String>,
    val minutes: List<String>,
    val seconds: List<String>,
    val to: List<String>,
    val never: List<String>,
) {
    companion object {
        private fun words(
            days: String,
            hours: String,
            minutes: String,
            seconds: String,
            to: String,
            never: List<String> = emptyList(),
        ) =
            TimeWords(
                days.split(' '),
                hours.split(' '),
                minutes.split(' '),
                seconds.split(' '),
                to.split(' '),
                never,
            )

        val all =
            mapOf(
                "de" to
                    words(
                        "tag tage tagen tg",
                        "stunde stunden std std. h",
                        "minute minuten min min. m",
                        "sekunde sekunden sek sek. s",
                        "bis",
                    ),
                "en" to
                    words(
                        "day days d",
                        "hour hours hr hr. hrs hrs. h",
                        "minute minutes min min. mins mins. m",
                        "second seconds sec sec. secs secs. s",
                        "to or",
                    ),
                "ar" to
                    words(
                        "يوم أيام يومين ي",
                        "ساعة ساعات ساعتين ساعه س",
                        "دقيقة دقائق دقيقتين دقيقه د",
                        "ثانية ثوان ثواني ثانيتين ث",
                        "إلى الى",
                    ),
                "cs" to
                    words(
                        "den dny dnů dní",
                        "hodina hodiny hodin hodinu hod hod. h",
                        "minuta minuty minut minutu min min.",
                        "sekunda sekundy sekund sekundu sek sek. s",
                        "až",
                    ),
                "da" to
                    words(
                        "dag dage d",
                        "time timer t t.",
                        "minut minutter min min.",
                        "sekund sekunder sek sek.",
                        "til",
                    ),
                "el" to
                    words(
                        "ημέρα ημέρες μέρα μέρες ημ. ημ",
                        "ώρα ώρες ώ. ώ",
                        "λεπτό λεπτά λεπτών λεπ. λεπ λ. λ",
                        "δευτερόλεπτο δευτερόλεπτα δευτ. δευτ δ. δ",
                        "έως με",
                    ),
                "es" to
                    words(
                        "día días d",
                        "hora horas h",
                        "minuto minutos min min.",
                        "segundo segundos seg seg. s",
                        "a o",
                    ),
                "fi" to
                    words(
                        "päivä päivää pv",
                        "tunti tuntia t",
                        "minuutti minuuttia min",
                        "sekunti sekuntia sek s",
                        "tai",
                    ),
                "fr" to
                    words(
                        "jour jours j",
                        "heure heures h",
                        "minute minutes min min. mn",
                        "seconde secondes sec sec. s",
                        "à ou",
                    ),
                "he" to
                    words(
                        "יום ימים יומיים",
                        "שעה שעות שעתיים שע׳",
                        "דקה דקות דק׳ דק",
                        "שנייה שניות שנ׳",
                        "עד",
                    ),
                "hi" to
                    words("दिन", "घंटा घंटे घंटों घं॰ घं", "मिनट मि॰ मि", "सेकंड सेकेंड से॰", "से"),
                "hu" to
                    words(
                        "nap napig",
                        "óra órát óráig ó",
                        "perc percig percet p",
                        "másodperc másodpercig mp",
                        "vagy",
                    ),
                "id" to
                    words("hari", "jam j", "menit mnt mnt. min", "detik dtk dtk.", "sampai hingga"),
                "it" to
                    words(
                        "giorno giorni gg gg.",
                        "ora ore h",
                        "minuto minuti min min.",
                        "secondo secondi sec sec. s",
                        "a o",
                    ),
                "ja" to words("日間 日", "時間", "分間 分", "秒間 秒", "から", listOf("分の")),
                "ko" to words("일간 일", "시간", "분간 분", "초간 초", "에서", listOf("분의")),
                "nb" to
                    words(
                        "dag dager d",
                        "time timer t t.",
                        "minutt minutter min min.",
                        "sekund sekunder sek sek.",
                        "til",
                    ),
                "nl" to
                    words(
                        "dag dagen d",
                        "uur uren u",
                        "minuut minuten min min.",
                        "seconde seconden sec sec. s",
                        "tot à",
                    ),
                "pl" to
                    words(
                        "dzień dni",
                        "godzina godziny godzin godzinę godz godz. h",
                        "minuta minuty minut minutę min min.",
                        "sekunda sekundy sekund sekundę sek sek. s",
                        "do",
                    ),
                "pt" to
                    words(
                        "dia dias d",
                        "hora horas h",
                        "minuto minutos min min.",
                        "segundo segundos seg seg. s",
                        "a ou",
                    ),
                "ro" to
                    words(
                        "zi zile",
                        "oră ore h",
                        "minut minute min min.",
                        "secundă secunde sec sec. s",
                        "până sau",
                    ),
                "ru" to
                    words(
                        "день дня дней дн дн.",
                        "час часа часов ч ч.",
                        "минута минуты минут минуту мин мин.",
                        "секунда секунды секунд секунду сек сек.",
                        "до",
                        listOf("ч. л", "ч.л", "ч л"),
                    ),
                "sv" to
                    words(
                        "dag dagar d",
                        "timme timmar tim tim. h t",
                        "minut minuter min min.",
                        "sekund sekunder sek sek. s",
                        "till",
                    ),
                "th" to words("วัน", "ชั่วโมง ชม.", "นาที", "วินาที", "ถึง"),
                "tr" to words("gün", "saat sa sa.", "dakika dk dk.", "saniye sn sn.", "ila"),
                "uk" to
                    words(
                        "день дні днів дн дн.",
                        "година години годин годину год год.",
                        "хвилина хвилини хвилин хвилину хв хв.",
                        "секунда секунди секунд секунду сек сек.",
                        "до",
                    ),
                "vi" to words("ngày", "giờ tiếng", "phút", "giây", "đến tới"),
                "zh" to words("天", "小时 小時 个小时 個小時", "分钟 分鐘 分", "秒钟 秒鐘 秒", "到 至", listOf("分之")),
            )

        fun of(l: Locale): List<TimeWords> {
            val own =
                when (val s = l.language) {
                    "no",
                    "nn" -> "nb"
                    "iw" -> "he"
                    "in" -> "id"
                    else -> s
                }
            return listOf("de", "en", own).distinct().mapNotNull(all::get)
        }
    }
}
