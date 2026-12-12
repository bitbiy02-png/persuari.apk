package com.example.data.content

data class BookChapter(
    val number: Int,
    val title: String,
    val subtitle: String = "",
    val paragraphs: List<String>
)

data class ExploreTopic(
    val id: String,
    val universe: String, // "COSMOS" or "LITERARY"
    val category: String,
    val title: String,
    val subtitle: String,
    val body: String,
    val keyFact: String,
    val author: String = "",
    val yearLabel: String = "",
    val shelfGroup: String = "",
    val authorBio: String = "",
    val imageUrl: String = "",
    val accentColorHex: String = "#5EC8F2",
    val chapters: List<BookChapter> = emptyList()
)

object ExploreCatalog {

    val dailyReflections: List<String> = listOf(
        "Semesta tidak terburu-buru; setiap bintang membakar cahayanya dalam kesabaran miliaran tahun.",
        "Menulis adalah cara terbaik agar pikiran yang fana memiliki tempat pulang.",
        "Kita adalah cara kosmos untuk mengenal dirinya sendiri. — Carl Sagan",
        "Kebahagiaan bukanlah sesuatu yang sudah jadi; ia tumbuh dari tindakan dan perenunganmu sendiri.",
        "Membaca adalah bepergian tanpa memindahkan langkah kaki dari beranda malam.",
        "Simpan kenangan bukan untuk terjebak di masa lalu, melainkan untuk memahami siapa dirimu hari ini."
    )

    val cosmosTopics: List<ExploreTopic> = listOf(
        ExploreTopic(
            id = "cosmos_enceladus",
            universe = "COSMOS",
            category = "Planetary Moon",
            shelfGroup = "Kosmos & Sains",
            author = "Misi Cassini NASA/ESA",
            yearLabel = "Saturnus VI",
            authorBio = "Pengamatan wahana Cassini atas bulan es Enceladus dan semburan air dari samudra bawah permukaannya.",
            title = "Enceladus",
            subtitle = "Bulan es Saturnus dengan geyser samudra bawah permukaan",
            body = "Salah satu bulan Saturnus yang paling memikat, Enceladus dinamai dari raksasa dalam mitologi Yunani. Permukaan esnya yang terang menyembunyikan samudra air asin cair dan memancarkan geyser es dari retakan kutub selatan—menjadikannya kandidat kuat penyangga kehidupan mikroba.",
            keyFact = "Wahana Cassini terbang menembus semburan uap air kutub selatan Enceladus dan mendeteksi molekul organik kompleks serta garam laut.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/PIA17202_-_Approaching_Enceladus.jpg?width=900",
            accentColorHex = "#3E98A8"
        ),
        ExploreTopic(
            id = "cosmos_kepler_186",
            universe = "COSMOS",
            category = "Solar System",
            shelfGroup = "Kosmos & Sains",
            author = "Observatorium Kepler NASA",
            yearLabel = "500 ly",
            authorBio = "Sistem bintang katai merah di rasi Cygnus yang memiliki eksoplanet seukuran Bumi di zona layak huni.",
            title = "Kepler-186 System",
            subtitle = "Sistem bintang berjarak 500 tahun cahaya dengan planet mirip Bumi",
            body = "Berjarak sekitar 500 tahun cahaya dari Bumi, sistem bintang ini menjadi sorotan dunia astronomi karena menampung Kepler-186f—eksoplanet pertama seukuran Bumi yang ditemukan mengorbit di zona layak huni bintangnya, tempat air cair berpotensi bertahan di permukaan.",
            keyFact = "Bintang induk Kepler-186 adalah katai merah M-dwarf yang berukuran lebih kecil dan lebih sejuk daripada Matahari.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/Kepler-186_f.jpg?width=900",
            accentColorHex = "#D28A47"
        ),
        ExploreTopic(
            id = "cosmos_j1407b",
            universe = "COSMOS",
            category = "Ringed Planet",
            shelfGroup = "Kosmos & Sains",
            author = "Observatorium SuperWASP",
            yearLabel = "434 ly",
            authorBio = "Dunia bercincin raksasa di rasi Centaurus dengan cakram cincin selebar puluhan juta kilometer.",
            title = "J1407b",
            subtitle = "Eksoplanet raksasa dengan sistem cincin kolosal melampaui Saturnus",
            body = "Berjarak sekitar 434 tahun cahaya, objek masif ini diyakini dikelilingi sistem cincin raksasa yang membentang jauh lebih lebar dan lebih masif daripada cincin Saturnus. Seandainya menggantikan posisi Saturnus di Tata Surya kita, cincinnya akan tampak beberapa kali lebih besar daripada Bulan purnama di langit malam.",
            keyFact = "Cincin J1407b diperkirakan memiliki diameter sekitar 120 juta kilometer dengan celah-celah yang mungkin menandai terbentuknya eksobulan.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/Saturn_during_Equinox.jpg?width=900",
            accentColorHex = "#CF593B"
        ),
        ExploreTopic(
            id = "cosmos_solar_system",
            universe = "COSMOS",
            category = "Tata Surya",
            shelfGroup = "Kosmos & Sains",
            author = "Arsip Astronomi",
            yearLabel = "4,6 Miliar Th",
            authorBio = "Ringkasan astronomi modern mengenai struktur tata surya dan wilayah tepi es di Sabuk Kuiper.",
            title = "Tata Surya & Sabuk Kuiper",
            subtitle = "Rumah gravitasi delapan planet yang mengorbit Matahari",
            body = "Tata Surya terbentuk sekitar 4,6 miliar tahun lalu dari keruntuhan gravitasi awan molekul raksasa. Sebagian besar massanya (lebih dari 99,8%) terkumpul pada Matahari, sementara sisanya membentuk delapan planet, satelit alami, sabuk asteroid di antara Mars dan Jupiter, serta wilayah es di Sabuk Kuiper yang menyimpan sisa-sisa awal pembentukan tata surya.",
            keyFact = "Cahaya dari Matahari membutuhkan sekitar 8 menit 20 detik untuk mencapai Bumi.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/Solar_system.jpg?width=900",
            accentColorHex = "#5A9CE6",
            chapters = listOf(
                BookChapter(
                    number = 1,
                    title = "Kelahiran Dari Awan Molekul",
                    subtitle = "4,6 Miliar Tahun Lalu",
                    paragraphs = listOf(
                        "Tata Surya kita bermula sebagai awan gas dan debu raksasa yang runtuh oleh gravitasinya sendiri. Di pusat pusaran yang semakin padat dan panas itu lahirlah Matahari, yang menampung lebih dari 99,8% massa keseluruhan tata surya.",
                        "Materi tersisa membentuk cakram protoplanet yang berputar, tempat butiran debu perlahan bertumbukan dan menggumpal menjadi planetesimal, lalu berkembang menjadi delapan planet yang kita kenal sekarang."
                    )
                ),
                BookChapter(
                    number = 2,
                    title = "Sabuk Kuiper & Batas Es",
                    subtitle = "Wilayah Luar Neptunus",
                    paragraphs = listOf(
                        "Di luar orbit Neptunus membentang Sabuk Kuiper, rumah bagi planet katai seperti Pluto dan Eris serta ribuan benda es purba yang nyaris tidak berubah sejak masa kelahiran tata surya.",
                        "Mempelajari wilayah terjauh ini membantu ilmuwan membaca sejarah awal terbentuknya planet-planet berbatu maupun raksasa gas."
                    )
                )
            )
        ),
        ExploreTopic(
            id = "cosmos_planets",
            universe = "COSMOS",
            category = "Planet",
            shelfGroup = "Kosmos & Sains",
            author = "Arsip Astronomi",
            yearLabel = "8 Planet",
            authorBio = "Kajian perbandingan empat planet terestrial bagian dalam dan empat raksasa gas/es di bagian luar.",
            title = "Dunia Berbatu dan Raksasa Gas",
            subtitle = "Dari Merkurius yang terik hingga Neptunus yang biru membeku",
            body = "Empat planet bagian dalam—Merkurius, Venus, Bumi, dan Mars—tersusun atas batuan silikat dan logam. Di luar garis beku terdapat Jupiter dan Saturnus sebagai raksasa gas yang didominasi hidrogen dan helium, serta Uranus dan Neptunus sebagai raksasa es yang kaya air, amonia, dan metana di bawah tekanan ekstrem.",
            keyFact = "Satu hari di Venus (rotasi pada porosnya) lebih lama daripada satu tahun revolusinya mengelilingi Matahari.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/1SWASP_J1407_and_J1407B_to_scale.png?width=900",
            accentColorHex = "#E09A58",
            chapters = listOf(
                BookChapter(
                    number = 1,
                    title = "Empat Dunia Terestrial",
                    subtitle = "Merkurius hingga Mars",
                    paragraphs = listOf(
                        "Planet bagian dalam terbentuk dekat dengan panas Matahari muda sehingga hanya unsur bertitik leleh tinggi seperti batuan silikat dan besi yang dapat bertahan dan memadat.",
                        "Meski mirip secara komposisi dasar, sejarah atmosfer membuat Venus menjadi rumah kaca ekstrem, Mars membeku dengan ngarai kering purba, dan Bumi memelihara lautan cair."
                    )
                )
            )
        ),
        ExploreTopic(
            id = "cosmos_stars",
            universe = "COSMOS",
            category = "Bintang",
            shelfGroup = "Kosmos & Sains",
            author = "Carl Sagan & Astrofisika",
            yearLabel = "Fusi Nuklir",
            authorBio = "Catatan astrofisika tentang evolusi bintang dari nebula pembibitan hingga supernova.",
            title = "Siklus Hidup Bintang",
            subtitle = "Lahir dari debu nebula, menyala lewat fusi nuklir",
            body = "Setiap bintang bermula di dalam awan gas dingin yang memadat hingga inti atom hidrogen melebur menjadi helium melalui fusi nuklir. Bintang bermassa sedang seperti Matahari akan mengembang menjadi raksasa merah dan berakhir sebagai katai putih yang dikelilingi nebula planetari, sedangkan bintang supermasif mengakhiri hidupnya dalam ledakan supernova yang menaburkan unsur-unsur berat ke seluruh galaksi.",
            keyFact = "Besi di dalam darah manusia dan kalsium pada tulang berasal dari reaksi fusi di dalam bintang-bintang purba.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/Orion_nebula.jpg?width=900",
            accentColorHex = "#8A82F5",
            chapters = listOf(
                BookChapter(
                    number = 1,
                    title = "Debu Bintang di Dalam Diri Kita",
                    subtitle = "Nukleosintesis Kosmik",
                    paragraphs = listOf(
                        "Setiap bintang menyala melalui keseimbangan antara gravitasi yang menarik ke dalam dan tekanan fusi nuklir yang mendorong ke luar. Ketika bahan bakar hidrogen habis, bintang bermassa raksasa merangkai unsur yang lebih berat hingga besi.",
                        "Saat meledak sebagai supernova, unsur karbon, oksigen, dan besi itu tersebar kembali ke ruang antarbintang—menjadi bahan baku planet baru sekaligus tubuh manusia."
                    )
                )
            )
        ),
        ExploreTopic(
            id = "cosmos_galaxies",
            universe = "COSMOS",
            category = "Galaksi",
            shelfGroup = "Kosmos & Sains",
            author = "Observatorium Kosmos",
            yearLabel = "100.000 ly",
            authorBio = "Eksplorasi struktur galaksi Bima Sakti, Andromeda, dan gugus lokal.",
            title = "Bima Sakti & Andromeda",
            subtitle = "Kota-kota bintang raksasa di lautan ruang-waktu",
            body = "Galaksi Bima Sakti adalah galaksi spiral berpalang berdiameter sekitar 100.000 tahun cahaya yang menampung ratusan miliar bintang. Tetangga besar terdekatnya, Galaksi Andromeda (M31), berjarak sekitar 2,5 juta tahun cahaya dan bergerak perlahan mendekati Bima Sakti untuk bergabung menjadi satu galaksi elips raksasa miliaran tahun mendatang.",
            keyFact = "Tata Surya kita membutuhkan sekitar 225–250 juta tahun (satu tahun kosmik) untuk mengorbit pusat Bima Sakti satu kali.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/Andromeda_Galaxy_(with_h-alpha).jpg?width=900",
            accentColorHex = "#7A8CF2",
            chapters = listOf(
                BookChapter(
                    number = 1,
                    title = "Sungai Susu di Langit Malam",
                    subtitle = "Lengan Orion Bima Sakti",
                    paragraphs = listOf(
                        "Bila kita menatap langit gelap jauh dari lampu kota, pita kabut putih yang membentang di atas kepala sesungguhnya adalah tepi cakram galaksi Bima Sakti yang dilihat dari dalam.",
                        "Matahari kita hanyalah satu titik tenang di salah satu lengan spiral bagian luar, berjarak sekitar 26.000 tahun cahaya dari pusat galaksi."
                    )
                )
            )
        ),
        ExploreTopic(
            id = "cosmos_nebulae",
            universe = "COSMOS",
            category = "Nebula",
            shelfGroup = "Kosmos & Sains",
            author = "Observatorium Kosmos",
            yearLabel = "M42",
            authorBio = "Pengamatan nebula emisi dan kawasan pembentuk bintang di rasi Orion.",
            title = "Nebula Orion & Pilar Penciptaan",
            subtitle = "Tempat pembibitan bintang di balik tirai gas bercahaya",
            body = "Nebula adalah awan debu, hidrogen, helium, dan gas terionisasi antarbintang. Nebula Orion (M42) dapat diamati dengan mata telanjang di langit malam yang gelap sebagai titik kabur di pedang rasi Orion. Di dalamnya, bintang-bintang muda memancarkan radiasi ultraviolet yang memahat gumpalan gas menjadi pemandangan bercahaya.",
            keyFact = "Nebula Carina dan Nebula Orion merupakan dua wilayah pembentuk bintang terdekat dan paling aktif yang dapat diamati dari Bumi.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/Orion_nebula.jpg?width=900",
            accentColorHex = "#D279B8"
        ),
        ExploreTopic(
            id = "cosmos_constellations",
            universe = "COSMOS",
            category = "Konstelasi",
            shelfGroup = "Kosmos & Sains",
            author = "Atlas Langit",
            yearLabel = "88 Rasi",
            authorBio = "Sejarah imajinasi astronomi pelaut Nusantara hingga katalog resmi IAU.",
            title = "Rasi Orion & Salib Selatan (Crux)",
            subtitle = "Peta imajinasi pelaut dan pengamat langit lintas peradaban",
            body = "Meskipun bintang-bintang dalam satu rasi sering kali terpisah ratusan tahun cahaya satu sama lain dalam kedalaman ruang tiga dimensi, polanya menjadi penunjuk arah dan penanda musim sejak zaman kuno. Di belahan langit selatan seperti Indonesia, rasi Crux (Gubuk Penceng) selalu menjadi penunjuk arah selatan yang andal, sedangkan Orion mendominasi langit malam pada musim tertentu.",
            keyFact = "Persatuan Astronomi Internasional (IAU) secara resmi membagi bola langit menjadi 88 rasi bintang.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/Sagittarius_A%2A_IN_NEAR-INFRARED_FROM_HUBBLE_(51656384512).jpg?width=900",
            accentColorHex = "#4CA6E8"
        ),
        ExploreTopic(
            id = "cosmos_facts",
            universe = "COSMOS",
            category = "Lubang Hitam",
            shelfGroup = "Kosmos & Sains",
            author = "Event Horizon Telescope",
            yearLabel = "Sgr A*",
            authorBio = "Pengantar singkat lubang hitam supermasif dan deteksi gelombang gravitasi.",
            title = "Lubang Hitam & Gelombang Gravitasi",
            subtitle = "Lengkungan ekstrem ruang-waktu menurut relativitas umum",
            body = "Ketika bintang sangat masif runtuh oleh gravitasinya sendiri, ia dapat membentuk lubang hitam dengan cakrawala peristiwa—batas di mana cahaya sekalipun tidak mampu meloloskan diri. Ketika dua lubang hitam bertabrakan jauh di alam semesta, riak ruang-waktu yang disebut gelombang gravitasi merambat ke segala arah dengan kecepatan cahaya dan berhasil dideteksi manusia sejak 2015.",
            keyFact = "Sagitarius A* adalah lubang hitam supermasif di pusat Bima Sakti dengan massa sekitar 4 juta kali massa Matahari.",
            imageUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/EHT_Sagittarius_A%2A.jpg?width=900",
            accentColorHex = "#E57A35"
        )
    )

    val literaryTopics: List<ExploreTopic> = LiteraryCatalogData.allLiteraryTopics

    val allTopics: List<ExploreTopic> = cosmosTopics + literaryTopics
}
