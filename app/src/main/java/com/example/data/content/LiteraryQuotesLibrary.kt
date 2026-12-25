package com.example.data.content

import java.util.Calendar
import kotlin.math.abs

data class LiteraryQuote(
    val id: String,
    val text: String,
    val author: String,
    val sourceNote: String,
    val eraOrRegion: String,
    val reflectionHint: String,
    val writingPrompt: String
)

/**
 * Curated literary & philosophical quotes attributed to famous real authors,
 * thinkers, and Islamic scholars. Rotates dynamically across time windows so
 * Lunari's Inspiration stays fresh, memorable, and grounded in real literature.
 */
object LiteraryQuotesLibrary {

    val quotes: List<LiteraryQuote> = listOf(
        LiteraryQuote(
            id = "pramoedya_menulis",
            text = "Orang boleh pandai setinggi langit, tapi selama ia tidak menulis, ia akan hilang di dalam masyarakat dan dari sejarah.",
            author = "Pramoedya Ananta Toer",
            sourceNote = "Rumah Kaca (Tetralogi Buru)",
            eraOrRegion = "Sastra Indonesia",
            reflectionHint = "Tulisan sederhana hari ini adalah jejak jernih yang tidak ikut larut oleh waktu.",
            writingPrompt = "Satu pelajaran kecil apa yang ingin kamu abadikan agar tidak hilang minggu depan?"
        ),
        LiteraryQuote(
            id = "buya_hamka_iman_akal",
            text = "Jangan takut jatuh, karena yang tidak pernah memanjatlah yang tidak pernah jatuh.",
            author = "Buya Hamka",
            sourceNote = "Nasihat & Karya Sastra",
            eraOrRegion = "Indonesia",
            reflectionHint = "Langkah yang terasa berat tetap lebih mulia daripada berhenti sebelum mencoba.",
            writingPrompt = "Keberanian kecil apa yang sedang ingin kamu latih pekan ini?"
        ),
        LiteraryQuote(
            id = "imam_syafii_ilmu",
            text = "Jika kamu tidak tahan terhadap lelahnya belajar, maka kamu harus menanggung perihnya kebodohan.",
            author = "Imam asy-Syafi'i",
            sourceNote = "Diwan asy-Syafi'i / Maqalah Klasik",
            eraOrRegion = "Khazanah Islam",
            reflectionHint = "Rasa lelah saat memahami hal baru adalah tanda pikiran sedang bertumbuh.",
            writingPrompt = "Satu topik apa yang sedang terasa menantang, namun layak kamu tekuni pelan-pelan?"
        ),
        LiteraryQuote(
            id = "rumi_luka_cahaya",
            text = "Luka adalah tempat di mana cahaya masuk ke dalam dirimu.",
            author = "Jalaluddin Rumi",
            sourceNote = "Kumpulan Puisi Rumi",
            eraOrRegion = "Persia Klasik",
            reflectionHint = "Pengalaman yang menyulitkan sering kali melatih kelembutan dan kedalaman hati.",
            writingPrompt = "Hikmah apa yang perlahan kamu temukan dari masa sulit yang pernah lewat?"
        ),
        LiteraryQuote(
            id = "sapardi_hujan_juni",
            text = "Tak ada yang lebih tabah dari hujan bulan Juni; dirahasiakannya rintik rindunya kepada pohon berbunga itu.",
            author = "Sapardi Djoko Damono",
            sourceNote = "Hujan Bulan Juni (1989)",
            eraOrRegion = "Puisi Indonesia",
            reflectionHint = "Ketulusan tidak selalu perlu suara keras; ia sering bekerja dengan diam dan sabar.",
            writingPrompt = "Kebaikan sederhana apa yang pernah kamu terima tanpa banyak kata?"
        ),
        LiteraryQuote(
            id = "chairil_anwar_hidup",
            text = "Hidup hanya menunda kekalahan.",
            author = "Chairil Anwar",
            sourceNote = "Derai-Derai Cemara (1949)",
            eraOrRegion = "Puisi Indonesia",
            reflectionHint = "Kesadaran akan fana justru mengajak kita hidup sungguh-sungguh dan penuh arti hari ini.",
            writingPrompt = "Hal bermakna apa yang tidak ingin terus kamu tunda?"
        ),
        LiteraryQuote(
            id = "marcus_aurelius_pikiran",
            text = "Kebahagiaan hidupmu bergantung pada kualitas pikiranmu.",
            author = "Marcus Aurelius",
            sourceNote = "Meditations",
            eraOrRegion = "Filsafat Stoa",
            reflectionHint = "Kita tidak selalu bisa mengatur keadaan di luar, tetapi dapat merawat cara kita menanggapinya.",
            writingPrompt = "Pikiran apa yang ingin kamu tenangkan agar harimu lebih lapang?"
        ),
        LiteraryQuote(
            id = "viktor_frankl_makna",
            text = "Di antara rangsangan dan respons terdapat ruang. Di dalam ruang itu terletak kekuatan kita untuk memilih respons.",
            author = "Viktor Frankl",
            sourceNote = "Man's Search for Meaning",
            eraOrRegion = "Psikologi & Sastra",
            reflectionHint = "Jeda beberapa detik sebelum bereaksi adalah awal dari kedewasaan batin.",
            writingPrompt = "Situasi apa yang hari ini bisa kamu tanggapi dengan jeda yang lebih tenang?"
        ),
        LiteraryQuote(
            id = "seneca_waktu",
            text = "Kita tidak diberi waktu yang sedikit, melainkan kita menyia-nyiakan banyak dari waktu itu.",
            author = "Seneca",
            sourceNote = "On the Shortness of Life",
            eraOrRegion = "Filsafat Romawi",
            reflectionHint = "Waktu terasa cukup saat kita memfokuskan perhatian pada hal yang benar-benar penting.",
            writingPrompt = "Kegiatan mana yang paling ingin kamu beri perhatian penuh hari ini?"
        ),
        LiteraryQuote(
            id = "al_ghazali_hati",
            text = "Ilmu tanpa amal adalah kegilaan, dan amal tanpa ilmu tidak akan terwujud.",
            author = "Imam al-Ghazali",
            sourceNote = "Ayyuhal Walad",
            eraOrRegion = "Khazanah Islam",
            reflectionHint = "Belajar menjadi utuh ketika pengetahuan menjelma menjadi sikap baik sehari-hari.",
            writingPrompt = "Satu ilmu yang sudah kamu tahu apa yang ingin kamu praktikkan hari ini?"
        ),
        LiteraryQuote(
            id = "khalil_gibran_keindahan",
            text = "Keindahan bukanlah pada wajah; keindahan adalah cahaya di dalam hati.",
            author = "Kahlil Gibran",
            sourceNote = "Karya Sastra & Aforisme",
            eraOrRegion = "Sastra Timur Tengah",
            reflectionHint = "Sikap jujur dan tutur kata yang halus meninggalkan kesan jauh lebih lama dari rupa.",
            writingPrompt = "Siapa orang di sekitarmu yang kebaikannya meneduhkan hatimu?"
        ),
        LiteraryQuote(
            id = "kartini_terang",
            text = "Habis gelap terbitlah terang.",
            author = "R.A. Kartini",
            sourceNote = "Door Duisternis tot Licht",
            eraOrRegion = "Indonesia",
            reflectionHint = "Malam sepanjang apa pun selalu mengarah pada fajar yang baru.",
            writingPrompt = "Harapan kecil apa yang membuatmu tetap melangkah minggu ini?"
        ),
        LiteraryQuote(
            id = "emily_dickinson_harapan",
            text = "Harapan adalah sesuatu yang bersayap, yang hinggap di dalam jiwa dan menyanyikan melodi tanpa kata.",
            author = "Emily Dickinson",
            sourceNote = "Hope is the thing with feathers",
            eraOrRegion = "Puisi Klasik",
            reflectionHint = "Bahkan di hari yang sunyi, harapan yang tenang tetap menjaga semangat tetap hidup.",
            writingPrompt = "Kalimat apa yang paling ingin kamu baca saat semangatmu sedang menurun?"
        ),
        LiteraryQuote(
            id = "saint_exupery_hati",
            text = "Seseorang hanya dapat melihat dengan jernih melalui hati; apa yang esensial tidak tampak oleh mata.",
            author = "Antoine de Saint-Exupéry",
            sourceNote = "Le Petit Prince (1943)",
            eraOrRegion = "Sastra Prancis",
            reflectionHint = "Hal paling berharga dalam hidup jarang terukur dengan angka atau teriakan.",
            writingPrompt = "Hal tak terlihat apa yang justru paling berarti dalam hidupmu sekarang?"
        ),
        LiteraryQuote(
            id = "dostoevsky_kesabaran",
            text = "Tidak ada yang lebih sulit selain kejujuran, dan tidak ada yang lebih mudah selain pujian kosong.",
            author = "Fyodor Dostoevsky",
            sourceNote = "Karya Sastra Rusia",
            eraOrRegion = "Sastra Dunia",
            reflectionHint = "Berani jujur pada diri sendiri membuka pintu perbaikan yang paling nyata.",
            writingPrompt = "Satu hal jujur apa yang sedang dirasakan hatimu hari ini?"
        ),
        LiteraryQuote(
            id = "tolstoy_perubahan",
            text = "Semua orang berpikir untuk mengubah dunia, tetapi tak seorang pun berpikir untuk mengubah dirinya sendiri.",
            author = "Leo Tolstoy",
            sourceNote = "Karya & Catatan Filsafat",
            eraOrRegion = "Sastra Rusia",
            reflectionHint = "Perubahan yang paling bertahan lama selalu dimulai dari kebiasaan kecil dalam diri.",
            writingPrompt = "Kebiasaan kecil apa yang paling mudah kamu perbaiki mulai hari ini?"
        ),
        LiteraryQuote(
            id = "rilke_pertanyaan",
            text = "Bersabarlah terhadap segala yang belum terjawab di dalam hatimu, dan belajarlah mencintai pertanyaan-pertanyaan itu sendiri.",
            author = "Rainer Maria Rilke",
            sourceNote = "Letters to a Young Poet (1903)",
            eraOrRegion = "Sastra Eropa",
            reflectionHint = "Tidak semua keresahan harus selesai seketika; sebagian hanya perlu waktu untuk matang.",
            writingPrompt = "Pertanyaan apa yang sedang kamu simpan dengan tenang belakangan ini?"
        ),
        LiteraryQuote(
            id = "kierkegaard_kehidupan",
            text = "Hidup hanya dapat dipahami jika kita menoleh ke belakang, tetapi ia harus dijalani dengan melangkah ke depan.",
            author = "Søren Kierkegaard",
            sourceNote = "Jurnal Pribadi (1843)",
            eraOrRegion = "Filsafat Denmark",
            reflectionHint = "Refleksi membantu kita belajar, bukan menahan langkah kita di masa lalu.",
            writingPrompt = "Langkah sederhana apa yang siap kamu ambil esok pagi?"
        ),
        LiteraryQuote(
            id = "ibnu_khaldun_manusia",
            text = "Manusia pada hakikatnya adalah anak dari kebiasaannya, bukan dari wataknya.",
            author = "Ibnu Khaldun",
            sourceNote = "Muqaddimah",
            eraOrRegion = "Khazanah Islam",
            reflectionHint = "Siapa kita di masa depan dibentuk oleh rutinitas tenang yang kita rawat setiap hari.",
            writingPrompt = "Kebiasaan baik apa yang sudah berhasil kamu jaga sejauh ini?"
        ),
        LiteraryQuote(
            id = "tagore_iman",
            text = "Iman adalah burung yang merasakan cahaya dan bernyanyi ketika fajar masih gelap.",
            author = "Rabindranath Tagore",
            sourceNote = "Fireflies / Koleksi Sastra",
            eraOrRegion = "Sastra India",
            reflectionHint = "Keyakinan yang tenang memberi kita keberanian berjalan sebelum jalan seluruhnya tampak.",
            writingPrompt = "Hal apa yang membuatmu tetap percaya bahwa hari baik akan datang?"
        ),
        LiteraryQuote(
            id = "buya_hamka_adab",
            text = "Kecantikan yang abadi terletak pada keelokan adab dan ketinggian ilmu seseorang, bukan pada wajah dan pakaiannya.",
            author = "Buya Hamka",
            sourceNote = "Lembaga Budi / Tasawuf Modern",
            eraOrRegion = "Indonesia",
            reflectionHint = "Ilmu yang disertai adab menjadikan keberadaan seseorang terasa menyejukkan.",
            writingPrompt = "Sikap baik apa yang ingin kamu bawa dalam percakapan hari ini?"
        ),
        LiteraryQuote(
            id = "camus_musim_dingin",
            text = "Di tengah musim dingin yang paling dalam, aku akhirnya belajar bahwa di dalam diriku ada musim panas yang tak terkalahkan.",
            author = "Albert Camus",
            sourceNote = "Return to Tipasa (1954)",
            eraOrRegion = "Esai Prancis",
            reflectionHint = "Ketangguhan sering kali baru terasa ketika kita melewati masa yang paling sunyi.",
            writingPrompt = "Kekuatan tersembunyi apa yang pernah membantumu melewati hari berat?"
        )
    )

    /**
     * Time-aware rotation bucket changing every hour so Lunari's Inspiration
     * feels alive and varied throughout the day, never repeating immediately.
     */
    fun pickQuote(
        calendar: Calendar = Calendar.getInstance(),
        manualOffset: Int = 0
    ): LiteraryQuote {
        val yearDay = calendar.get(Calendar.YEAR) * 366 + calendar.get(Calendar.DAY_OF_YEAR)
        val hourSlot = calendar.get(Calendar.HOUR_OF_DAY) // rotates every hour
        val hash = abs((yearDay * 31 + hourSlot * 7 + manualOffset * 13))
        return quotes[hash % quotes.size]
    }
}
