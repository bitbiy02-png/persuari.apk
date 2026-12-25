package com.example.data.iman

/**
 * Curated introductory Islamic learning library for Ruang Iman.
 * Covers Hadis, Al-Qur'an (tadabbur tematik), Akidah, Akhlak, Fikih,
 * Sejarah Islam, Kisah Para Nabi, and Pengetahuan Dasar.
 *
 * Strict integrity rule: never fabricates verbatim Arabic Qur'an or hadith text;
 * provides honest thematic summaries with verifiable Surah/Ayat and classical
 * collection citations, noting differing scholarly views where relevant.
 */
object IslamicLearningCatalog {
    val topics: List<IslamicLearningTopic> = listOf(
        // 1. Hadis
        IslamicLearningTopic(
            id = "hadis_niat_amal",
            category = IslamicLearningCategory.HADIS,
            title = "Setiap Amal Bergantung pada Niat",
            summary = "Pelajaran utama tentang meluruskan tujuan hati sebelum berbuat sesuatu.",
            content = "Hadis pertama dalam Shahih al-Bukhari dan Arba'in an-Nawawi menjelaskan prinsip mendasar " +
                "bahwa nilai suatu amal sangat bergantung pada niatnya, dan seseorang memperoleh apa yang ia niatkan.\n\n" +
                "Para ulama menjelaskan bahwa niat bukan sekadar ucapan lisan, melainkan kesungguhan hati untuk " +
                "mengarahkan tindakan—baik ibadah maupun aktivitas harian seperti belajar dan bekerja—agar bernilai " +
                "kebaikan dan ketulusan.\n\n" +
                "Refleksi praktis: sebelum memulai langkah besar atau kecil hari ini, luangkan beberapa detik untuk " +
                "menanyakan pada diri sendiri mengapa kita melakukannya.",
            reference = "Hadis 'Umar bin al-Khattab — Shahih al-Bukhari (no. 1), Shahih Muslim (no. 1907), dan Arba'in an-Nawawi (no. 1).",
            sourceNote = "Ringkasan tematik; rujuk teks lengkap Arab dan syarah pada kitab rujukan asli.",
            estimatedMinutes = 3,
            badgeHint = "Hadis Pilihan",
            artPaletteIndex = 0
        ),
        IslamicLearningTopic(
            id = "hadis_kemudahan_dan_lembut",
            category = IslamicLearningCategory.HADIS,
            title = "Agama yang Mudah dan Memberi Kabar Gembira",
            summary = "Bimbingan Nabi agar beragama dengan tenang, bertahap, dan tidak mempersulit diri.",
            content = "Dalam nasihat kepada para sahabat yang diutus untuk berdakwah dan mengajar, Rasulullah " +
                "menekankan agar memudahkan dan tidak mempersulit, serta memberi kabar gembira dan tidak membuat orang " +
                "menjauh.\n\n" +
                "Imam an-Nawawi dan ulama hadis lainnya menafsirkan prinsip ini sebagai ajakan untuk membangun " +
                "kebiasaan ibadah secara bertahap dan wajar sesuai kemampuan, terutama bagi yang sedang belajar.\n\n" +
                "Pelajaran ini juga relevan saat kita berinteraksi dengan orang lain: sampaikan kebaikan dengan bahasa " +
                "yang menenangkan, sabar, dan penuh empati.",
            reference = "Hadis Anas bin Malik — Shahih al-Bukhari (no. 69) dan Shahih Muslim (no. 1734).",
            sourceNote = "Penjelasan tematik untuk pembaca pemula tanpa mengarang matan hadis.",
            estimatedMinutes = 3,
            badgeHint = "Ketenangan",
            artPaletteIndex = 1
        ),
        IslamicLearningTopic(
            id = "hadis_tinggalkan_yang_meragukan",
            category = IslamicLearningCategory.HADIS,
            title = "Menjauhi Hal yang Meragukan",
            summary = "Kejernihan hati lahir dari keberanian memilih hal yang jelas dan baik.",
            content = "Salah satu hadis pokok dalam Arba'in an-Nawawi mengajak seorang Muslim untuk meninggalkan " +
                "perkara yang menimbulkan keraguan menuju perkara yang tidak meragukan. Di dalamnya juga ditekankan " +
                "bahwa kejujuran membawa ketenangan, sedangkan dusta menimbulkan kegelisahan.\n\n" +
                "Dalam kehidupan modern yang penuh informasi dan pilihan, prinsip ini membantu kita menyaring " +
                "ucapan, kabar, maupun keputusan harian agar hati tetap lapang dan tidak mudah goyah.",
            reference = "Hadis al-Hasan bin 'Ali — Sunan at-Tirmidzi (no. 2518) dan Arba'in an-Nawawi (no. 11).",
            sourceNote = "Rujukan derajat hadis dinilai hasan sahih oleh Imam at-Tirmidzi; periksa syarah ulama untuk detail.",
            estimatedMinutes = 3,
            badgeHint = "Arba'in Nawawi",
            artPaletteIndex = 2
        ),
        IslamicLearningTopic(
            id = "hadis_menjaga_lisan",
            category = IslamicLearningCategory.HADIS,
            title = "Berkata Baik atau Memilih Diam",
            summary = "Etika berbicara, menulis, dan bermedia sosial dengan hati-hati.",
            content = "Sebuah hadis masyhur mengaitkan kualitas iman seseorang dengan tiga sikap sosial: berkata " +
                "yang baik atau diam, memuliakan tetangga, dan memuliakan tamu.\n\n" +
                "Di era digital, 'lisan' juga mencakup komentar, pesan singkat, dan tulisan yang kita bagikan. " +
                "Mengambil jeda sejenak sebelum menanggapi sesuatu sering kali menyelamatkan banyak hati dari " +
                "kesalahpahaman.",
            reference = "Hadis Abu Hurairah — Shahih al-Bukhari (no. 6018) dan Shahih Muslim (no. 47).",
            sourceNote = "Ringkasan makna; silakan baca syarah Riyadhus Shalihin untuk penjelasan lanjutan.",
            estimatedMinutes = 2,
            badgeHint = "Etika Sosial",
            artPaletteIndex = 3
        ),

        // 2. Al-Qur'an (Tadabbur Tematik — tanpa mengarang teks Arab ayat)
        IslamicLearningTopic(
            id = "quran_al_fatihah",
            category = IslamicLearningCategory.QURAN_TADABBUR,
            title = "Tadabbur Surah Al-Fatihah",
            summary = "Mengenal pesan kasih sayang, rasa syukur, dan permohonan petunjuk pada surat pembuka.",
            content = "Al-Fatihah disebut Ummul Kitab (induk Al-Qur'an) karena merangkum pokok-pokok pesan " +
                "keimanan dalam tujuh ayat yang dibaca berulang setiap hari.\n\n" +
                "Strukturnya bergerak dari pujian kepada Allah Yang Maha Pengasih dan Maha Penyayang, pengakuan " +
                "tentang hari pertanggungjawaban, pernyataan penghambaan dan permohonan pertolongan, hingga doa " +
                "agar selalu ditunjukkan jalan yang lurus.\n\n" +
                "Ketuk tombol buka surah di bawah untuk membaca teks Utsmani Al-Fatihah secara langsung melalui " +
                "pembaca Al-Qur'an Persuari.",
            reference = "QS. Al-Fatihah (1): 1–7; tafsir ringkas ulama klasik seperti Tafsir Ibnu Katsir.",
            sourceNote = "Tidak menampilkan teks ayat buatan AI; gunakan pembaca Al-Qur'an Tanzil terverifikasi.",
            linkedSurah = 1,
            estimatedMinutes = 4,
            badgeHint = "Surah ke-1",
            artPaletteIndex = 4
        ),
        IslamicLearningTopic(
            id = "quran_asy_syarh",
            category = IslamicLearningCategory.QURAN_TADABBUR,
            title = "Pesan Kelapangan dalam QS. Asy-Syarh",
            summary = "Pengingat lembut bahwa di balik setiap kesulitan selalu menyertai kemudahan.",
            content = "Surah Asy-Syarh (al-Insyirah) terdiri dari delapan ayat pendek yang turun pada masa " +
                "penuh tekanan di Makkah untuk menenangkan hati Nabi Muhammad.\n\n" +
                "Pengulangan pesan bahwa bersama kesulitan ada kemudahan memberi ruang bernapas bagi siapa pun " +
                "yang sedang lelah. Ayat penutupnya mengajak kita untuk tidak larut dalam kesibukan tanpa arah, " +
                "melainkan kembali berharap dengan tulus kepada Allah setelah menyelesaikan ikhtiar.",
            reference = "QS. Asy-Syarh (94): 1–8.",
            sourceNote = "Tadabbur ringkas; buka Surah 94 pada pembaca Al-Qur'an untuk teks asli.",
            linkedSurah = 94,
            estimatedMinutes = 3,
            badgeHint = "Surah ke-94",
            artPaletteIndex = 0
        ),
        IslamicLearningTopic(
            id = "quran_ad_duha",
            category = IslamicLearningCategory.QURAN_TADABBUR,
            title = "Penghiburan Lembut di QS. Ad-Duha",
            summary = "Belajar bangkit dari masa sunyi dan tidak merasa ditinggalkan.",
            content = "Surah Ad-Duha turun ketika wahyu sempat terhenti beberapa waktu, sehingga muncul rasa " +
                "gelisah. Melalui sumpah dengan waktu pagi yang terang dan malam yang tenang, Allah menegaskan " +
                "bahwa Dia tidak meninggalkan hamba-Nya.\n\n" +
                "Di bagian akhir, surah ini mengarahkan rasa syukur menuju tindakan nyata: menjaga hati agar " +
                "tidak kasar kepada anak yatim maupun orang yang meminta bantuan, serta mensyukuri nikmat dengan " +
                "kerendahan hati.",
            reference = "QS. Ad-Duha (93): 1–11.",
            sourceNote = "Buka Surah 93 di menu Al-Qur'an untuk membaca teks Utsmani verbatim.",
            linkedSurah = 93,
            estimatedMinutes = 3,
            badgeHint = "Surah ke-93",
            artPaletteIndex = 1
        ),
        IslamicLearningTopic(
            id = "quran_al_asr",
            category = IslamicLearningCategory.QURAN_TADABBUR,
            title = "Makna Waktu dalam QS. Al-'Asr",
            summary = "Tiga ayat singkat yang merangkum resep agar hidup tidak merugi.",
            content = "Imam asy-Syafi'i pernah mengungkapkan betapa mendalamnya Surah Al-'Asr meski hanya terdiri " +
                "dari tiga ayat. Surah ini mengingatkan tentang berharganya waktu dan empat penopang keselamatan: " +
                "iman yang kokoh, amal kebaikan, saling menasihati dalam kebenaran, dan saling menasihati dalam " +
                "kesabaran.\n\n" +
                "Perhatikan bahwa dua pilar terakhir bersifat sosial—kita bertumbuh baik tidak sendirian, tetapi " +
                "melalui lingkungan yang saling mengingatkan dengan lembut.",
            reference = "QS. Al-'Asr (103): 1–3; Tafsir Ibnu Katsir.",
            sourceNote = "Buka Surah 103 pada fitur Al-Qur'an untuk membaca ayat lengkap.",
            linkedSurah = 103,
            estimatedMinutes = 2,
            badgeHint = "Surah ke-103",
            artPaletteIndex = 2
        ),

        // 3. Akidah
        IslamicLearningTopic(
            id = "akidah_rukun_iman",
            category = IslamicLearningCategory.AKIDAH,
            title = "Mengenal Enam Rukun Iman",
            summary = "Fondasi keyakinan seorang Muslim yang mencakup enam perkara pokok.",
            content = "Rukun iman terdiri dari iman kepada Allah, malaikat-malaikat-Nya, kitab-kitab-Nya, " +
                "rasul-rasul-Nya, hari akhir, serta qada dan qadar (ketetapan baik dan buruk dari Allah). " +
                "Keenam fondasi ini membentuk cara pandang seorang Muslim terhadap tujuan hidup, tanggung jawab, " +
                "dan ketenangan batin ketika menghadapi ujian.\n\n" +
                "Mempelajari rukun iman bukan hanya untuk dihafal, melainkan untuk menghadirkan rasa dekat " +
                "dan berharap kepada Allah dalam kehidupan sehari-hari.",
            reference = "Hadis Jibril — Shahih Muslim (Kitab al-Iman, no. 8) dan QS. Al-Baqarah (2): 285.",
            sourceNote = "Ringkasan tematik; silakan baca teks asli melalui Al-Qur'an dan kitab hadis rujukan.",
            linkedSurah = 2,
            estimatedMinutes = 4,
            badgeHint = "Fondasi",
            artPaletteIndex = 3
        ),
        IslamicLearningTopic(
            id = "akidah_tauhid_sederhana",
            category = IslamicLearningCategory.AKIDAH,
            title = "Tauhid dalam Keseharian",
            summary = "Memahami makna mengesakan Allah dalam niat, ibadah, dan pengharapan.",
            content = "Tauhid berarti meyakini keesaan Allah sebagai satu-satunya Pencipta, Pemelihara, " +
                "dan yang berhak disembah. Dalam praktik harian, tauhid tercermin lewat meluruskan niat " +
                "saat beramal, memohon pertolongan utama kepada Allah, serta tetap berusaha dengan ikhtiar " +
                "yang jujur tanpa menggantungkan hati secara berlebihan pada hasil duniawi.\n\n" +
                "Ulama memiliki ragam cara dalam membagi penjelasan tauhid (seperti pendekatan tiga pembagian " +
                "atau pembahasan sifat-sifat Allah), namun semuanya bermuara pada kemurnian ibadah kepada Allah.",
            reference = "QS. Al-Ikhlas (112): 1–4 dan QS. Al-Fatihah (1): 5.",
            sourceNote = "Menjelaskan adanya variasi metodologi pengajaran di kalangan ulama klasik.",
            linkedSurah = 112,
            estimatedMinutes = 3,
            badgeHint = "Tauhid",
            artPaletteIndex = 4
        ),
        IslamicLearningTopic(
            id = "akidah_tawakal_ikhtiar",
            category = IslamicLearningCategory.AKIDAH,
            title = "Keseimbangan Ikhtiar dan Tawakal",
            summary = "Berusaha sungguh-sungguh sambil menjaga hati tetap tenang menghadapi hasil.",
            content = "Tawakal sering disalahpahami sebagai sikap pasrah tanpa berusaha. Dalam ajaran Islam, " +
                "tawakal selalu berjalan berdampingan dengan ikhtiar yang sungguh-sungguh, perencanaan yang baik, " +
                "dan kehati-hatian.\n\n" +
                "Setelah upaya terbaik dilakukan, hati belajar menyerahkan hasil akhirnya kepada Allah agar tidak " +
                "terjebak dalam kecemasan berlebihan maupun keangkuhan ketika berhasil.",
            reference = "QS. Ali 'Imran (3): 159 dan QS. At-Talaq (65): 3.",
            sourceNote = "Penjelasan tematik tentang keseimbangan usaha dan ketenangan hati.",
            linkedSurah = 3,
            estimatedMinutes = 3,
            badgeHint = "Refleksi Iman",
            artPaletteIndex = 0
        ),

        // 4. Akhlak
        IslamicLearningTopic(
            id = "akhlak_jujur_amanah",
            category = IslamicLearningCategory.AKHLAK,
            title = "Kejujuran dan Menjaga Amanah",
            summary = "Ciri dasar kepribadian yang menumbuhkan kepercayaan dalam diri dan sesama.",
            content = "Kejujuran (ash-shidq) mencakup keselarasan antara ucapan, niat, dan perbuatan. " +
                "Amanah tidak hanya berkaitan dengan barang titipan, tetapi juga waktu, janji, tanggung jawab " +
                "pekerjaan, serta rahasia orang lain.\n\n" +
                "Membangun akhlak dimulai dari langkah sederhana: menepati janji kecil, berkata benar " +
                "dengan cara yang lembut, dan meminta maaf dengan tulus ketika keliru.",
            reference = "QS. An-Nisa' (4): 58 dan Shahih al-Bukhari (Kitab al-Adab, bab kejujuran).",
            sourceNote = "Penjelasan ringkas berbasis prinsip Al-Qur'an dan hadis.",
            linkedSurah = 4,
            estimatedMinutes = 3,
            badgeHint = "Integritas",
            artPaletteIndex = 1
        ),
        IslamicLearningTopic(
            id = "akhlak_birrul_walidain",
            category = IslamicLearningCategory.AKHLAK,
            title = "Berbakti kepada Orang Tua",
            summary = "Menempatkan kelembutan tutur kata dan perhatian sebagai wujud syukur.",
            content = "Al-Qur'an menempatkan perintah berbuat baik kepada kedua orang tua berdampingan " +
                "dengan perintah beribadah kepada Allah. Bentuk baktinya beragam sesuai keadaan: menjaga nada suara, " +
                "mendengarkan dengan sabar, membantu kebutuhan sehari-hari, dan mendoakan kebaikan bagi mereka.\n\n" +
                "Jika terdapat perbedaan pendapat dalam keluarga, Islam menganjurkan tetap menjaga adab dan " +
                "komunikasi yang penuh hormat.",
            reference = "QS. Al-Isra' (17): 23–24 dan QS. Luqman (31): 14–15.",
            sourceNote = "Rujukan ayat dapat dibuka langsung pada fitur Al-Qur'an.",
            linkedSurah = 17,
            estimatedMinutes = 3,
            badgeHint = "Keluarga",
            artPaletteIndex = 2
        ),
        IslamicLearningTopic(
            id = "akhlak_sabar_dan_syukur",
            category = IslamicLearningCategory.AKHLAK,
            title = "Dua Sayap Kehidupan: Sabar dan Syukur",
            summary = "Merawat keteguhan saat diuji dan kerendahan hati saat diberi kelapangan.",
            content = "Para ulama akhlak seperti Imam al-Ghazali dan Ibnul Qayyim menggambarkan sabar dan syukur " +
                "sebagai dua sisi yang menopang kesehatan jiwa seorang mukmin. Sabar bukan berarti menahan rasa sakit " +
                "tanpa arah, melainkan menjaga ucapan dan keputusan agar tetap berada di jalan yang baik.\n\n" +
                "Syukur pun melampaui lisan: ia hadir saat kita mengenali nikmat kecil, menghargainya, dan memakainya " +
                "untuk hal yang bermanfaat.",
            reference = "QS. Ibrahim (14): 7 dan Shahih Muslim (no. 2999).",
            sourceNote = "Sintesis pengantar dari literatur akhlak Islam klasik.",
            linkedSurah = 14,
            estimatedMinutes = 3,
            badgeHint = "Tazkiyah",
            artPaletteIndex = 3
        ),

        // 5. Fikih
        IslamicLearningTopic(
            id = "fikih_wudhu_ringkas",
            category = IslamicLearningCategory.FIKIH,
            title = "Pokok-Pokok Wudu dan Bersuci",
            summary = "Pengantar rukun wudu sebagai persiapan sebelum melaksanakan salat.",
            content = "Bersuci (thaharah) merupakan syarat sah salat. Rukun wudu yang disebutkan dalam " +
                "QS. Al-Ma'idah ayat 6 meliputi: membasuh wajah, membasuh kedua tangan hingga siku, " +
                "mengusap kepala, dan membasuh kedua kaki hingga mata kaki.\n\n" +
                "Dalam rincian tambahan seperti niat, tertib, dan kadar mengusap kepala, terdapat perbedaan " +
                "pandangan di antara mazhab fikih (Hanafi, Maliki, Syafi'i, dan Hanbali). Untuk praktik " +
                "sehari-hari, disarankan mempelajari satu mazhab secara runtut bersama guru tepercaya.",
            reference = "QS. Al-Ma'idah (5): 6; literatur fikih empat mazhab.",
            sourceNote = "Menunjukkan adanya perbedaan pendapat fikih yang diakui.",
            linkedSurah = 5,
            estimatedMinutes = 4,
            badgeHint = "Ibadah",
            artPaletteIndex = 4
        ),
        IslamicLearningTopic(
            id = "fikih_salat_lima_waktu",
            category = IslamicLearningCategory.FIKIH,
            title = "Salat Lima Waktu sebagai Tiang Rutinitas",
            summary = "Mengenal jadwal lima salat wajib dan maknanya bagi ketenangan jiwa.",
            content = "Salat wajib lima waktu terdiri dari Subuh (2 rakaat), Zuhur (4 rakaat), Asar (4 rakaat), " +
                "Magrib (3 rakaat), dan Isya (4 rakaat). Selain menjadi kewajiban ibadah, waktu-waktu salat " +
                "membantu membagi ritme hari menjadi jeda-jeda untuk menenangkan hati dan mengingat Allah.\n\n" +
                "Detail teknis seperti bacaan doa iftitah, qunut Subuh, atau tata cara duduk tasyahud memiliki " +
                "beberapa variasi sahih di kalangan ulama fikih.",
            reference = "QS. Al-Baqarah (2): 238, QS. Hud (11): 114, dan Shahih al-Bukhari (Kitab al-Mawaqit).",
            sourceNote = "Pengantar umum; rincian tata cara mengikuti panduan mazhab yang dipelajari.",
            linkedSurah = 11,
            estimatedMinutes = 4,
            badgeHint = "Fikih Harian",
            artPaletteIndex = 0
        ),
        IslamicLearningTopic(
            id = "fikih_etika_berbeda_mazhab",
            category = IslamicLearningCategory.FIKIH,
            title = "Memahami Perbedaan Pendapat Fikih",
            summary = "Mengapa ulama dapat berbeda dalam rincian hukum cabang dan bagaimana bersikap bijak.",
            content = "Dalam sejarah Islam, perbedaan pendapat pada masalah cabang fikih (furu'iyyah) adalah " +
                "hal yang lumrah dan lahir dari metode ijtihad yang sama-sama menghormati Al-Qur'an dan Sunnah.\n\n" +
                "Faktor penyebabnya antara lain perbedaan pemahaman bahasa Arab, perbedaan jalur hadis yang sampai " +
                "kepada ulama, serta kaidah usul fikih yang digunakan. Memahami hal ini menumbuhkan lapang dada " +
                "sekaligus mendorong kita terus belajar dari guru yang berilmu.",
            reference = "Pengantar Ilmu Fikih & Usul Fikih; karya perbandingan mazhab seperti Bidayatul Mujtahid (Ibnu Rusyd).",
            sourceNote = "Membantu membangun literasi fikih yang tenang dan tidak menghakimi.",
            estimatedMinutes = 4,
            badgeHint = "Wawasan Fikih",
            artPaletteIndex = 1
        ),

        // 6. Sejarah Islam
        IslamicLearningTopic(
            id = "sejarah_hijrah_madinah",
            category = IslamicLearningCategory.SEJARAH_ISLAM,
            title = "Hijrah ke Madinah dan Persaudaraan",
            summary = "Tonggak pembangunan masyarakat Islam yang inklusif dan saling menolong.",
            content = "Peristiwa Hijrah Nabi Muhammad dari Makkah ke Madinah menjadi titik awal penanggalan " +
                "Hijriah. Setibanya di Madinah, langkah-langkah utama yang ditempuh antara lain membangun " +
                "masjid sebagai pusat ibadah dan belajar, mempersaudarakan kaum Muhajirin dan Anshar, " +
                "serta menyusun Piagam Madinah untuk mengatur hidup berdampingan.\n\n" +
                "Peristiwa ini mengajarkan bahwa membangun kebaikan membutuhkan kesabaran, perencanaan, " +
                "dan semangat saling menguatkan.",
            reference = "Sirah Nabawiyah (Ibnu Hisyam / Ar-Rahiq Al-Makhtum oleh Shafiyyurrahman al-Mubarakfuri).",
            sourceNote = "Ringkasan historis populer untuk pembaca pemula.",
            estimatedMinutes = 4,
            badgeHint = "Sirah",
            artPaletteIndex = 2
        ),
        IslamicLearningTopic(
            id = "sejarah_tradisi_ilmu",
            category = IslamicLearningCategory.SEJARAH_ISLAM,
            title = "Tradisi Keilmuan dalam Peradaban Islam",
            summary = "Bagaimana ulama dan ilmuwan merawat budaya membaca, mencatat, dan meneliti.",
            content = "Sejak wahyu pertama yang mengajak membaca, tradisi keilmuan berkembang pesat di dunia Islam. " +
                "Kota-kota seperti Baghdad, Kairo, dan Cordoba melahirkan perpustakaan, majelis ilmu, dan " +
                "tokoh-tokoh lintas bidang seperti Al-Khawarizmi dalam matematika, Ibnu Sina dalam kedokteran, " +
                "serta Imam al-Bukhari dalam pengumpulan hadis.\n\n" +
                "Semangat mencatat dan memverifikasi sumber tetap relevan hingga hari ini dalam kehidupan belajar kita.",
            reference = "Kajian sejarah peradaban Islam klasik; QS. Al-'Alaq (96): 1–5.",
            sourceNote = "Gambaran umum sejarah keilmuan.",
            linkedSurah = 96,
            estimatedMinutes = 4,
            badgeHint = "Peradaban",
            artPaletteIndex = 3
        ),

        // 7. Kisah Para Nabi
        IslamicLearningTopic(
            id = "kisah_nabi_ibrahim",
            category = IslamicLearningCategory.KISAH_NABI,
            title = "Nabi Ibrahim: Keteguhan Mencari Kebenaran",
            summary = "Pelajaran dari keberanian berpikir jernih dan ketundukan hati kepada Allah.",
            content = "Kisah Nabi Ibrahim mengajarkan perjalanan mencari kebenaran dengan akal sehat dan hati " +
                "yang jujur. Di tengah masyarakat yang menyembah berhala, beliau tetap tenang, santun saat " +
                "berdialog dengan ayahnya, serta teguh memegang tauhid.\n\n" +
                "Dari keluarga beliau pula tumbuh teladan kesabaran dan ketaatan melalui Nabi Ismail dan " +
                "Nabi Ishaq, yang jejaknya dikenang dalam ibadah haji dan kurban.",
            reference = "QS. Al-An'am (6): 74–79 dan QS. Maryam (19): 41–48.",
            sourceNote = "Ringkasan tematik merujuk pada kisah dalam Al-Qur'an.",
            linkedSurah = 19,
            estimatedMinutes = 4,
            badgeHint = "Teladan",
            artPaletteIndex = 4
        ),
        IslamicLearningTopic(
            id = "kisah_nabi_yusuf",
            category = IslamicLearningCategory.KISAH_NABI,
            title = "Nabi Yusuf: Kesabaran dan Memaafkan",
            summary = "Perjalanan dari ujian berat menuju kelapangan hati untuk memberi maaf.",
            content = "Surah Yusuf menuturkan perjalanan panjang Nabi Yusuf menghadapi rasa iri saudara-saudaranya, " +
                "keterasingan, fitnah, hingga penjara. Sepanjang ujian itu, beliau menjaga integritas diri dan " +
                "kesabaran.\n\n" +
                "Ketika akhirnya diberi kedudukan dan bertemu kembali dengan saudara-saudaranya, beliau memilih " +
                "mempersatukan keluarga dengan memaafkan tanpa menuntut balas.",
            reference = "QS. Yusuf (12): keseluruhan surah, khususnya ayat 90–92.",
            sourceNote = "Pelajaran akhlak dari kisah dalam Al-Qur'an.",
            linkedSurah = 12,
            estimatedMinutes = 5,
            badgeHint = "Kisah Qur'ani",
            artPaletteIndex = 0
        ),
        IslamicLearningTopic(
            id = "kisah_nabi_musa",
            category = IslamicLearningCategory.KISAH_NABI,
            title = "Nabi Musa: Keberanian dan Doa Kelapangan",
            summary = "Menghadapi tugas berat dengan memohon keluasan dada dan bantuan saudara.",
            content = "Saat diperintahkan berdialog dengan Fir'aun, Nabi Musa tidak menyembunyikan rasa takut dan " +
                "keterbatasannya. Beliau memohon kepada Allah kelapangan dada, kemudahan urusan, kefasihan " +
                "lisan, dan pendampingan saudaranya, Nabi Harun.\n\n" +
                "Kisah ini mengajarkan bahwa mengakui keterbatasan diri di hadapan Allah bukan kelemahan, " +
                "melainkan awal dari keberanian yang tenang.",
            reference = "QS. Taha (20): 25–36.",
            sourceNote = "Ringkasan kisah tematik; baca Surah 20 untuk teks Al-Qur'an lengkap.",
            linkedSurah = 20,
            estimatedMinutes = 4,
            badgeHint = "Keberanian",
            artPaletteIndex = 1
        ),

        // 8. Pengetahuan Dasar Islam
        IslamicLearningTopic(
            id = "dasar_rukun_islam",
            category = IslamicLearningCategory.PENGETAHUAN_DASAR,
            title = "Mengenal Lima Rukun Islam",
            summary = "Lima pilar amal utama yang menjadi kerangka kehidupan seorang Muslim.",
            content = "Rukun Islam terdiri dari lima perkara: mengucapkan dua kalimat syahadat, mendirikan salat, " +
                "menunaikan zakat, berpuasa di bulan Ramadan, dan menunaikan ibadah haji bagi yang mampu.\n\n" +
                "Kelima rukun ini menyeimbangkan hubungan dengan Allah dan kepedulian terhadap sesama manusia.",
            reference = "Hadis Ibnu Umar — Shahih al-Bukhari (no. 8) dan Shahih Muslim (no. 16).",
            sourceNote = "Materi dasar untuk pengenalan.",
            estimatedMinutes = 3,
            badgeHint = "Dasar Islam",
            artPaletteIndex = 2
        ),
        IslamicLearningTopic(
            id = "dasar_membaca_bertahap",
            category = IslamicLearningCategory.PENGETAHUAN_DASAR,
            title = "Adab dan Kebiasaan Membaca Al-Qur'an",
            summary = "Tips membangun rutinitas kecil yang konsisten dan menenangkan hati.",
            content = "Membaca Al-Qur'an secara perlahan dan rutin—walau hanya satu halaman setiap hari—membantu " +
                "menjaga kedekatan dengan pesan-pesannya. Beberapa adab yang dianjurkan para ulama meliputi " +
                "membaca dengan niat ikhlas, memilih suasana tenang, memperhatikan tajwid sebisa mungkin, dan " +
                "merenungi terjemahan ayat.\n\n" +
                "Jika sedang belajar mengeja huruf atau melancarkan bacaan, teruskan secara bertahap tanpa merasa " +
                "terbebani; proses belajar sangat dihargai dalam Islam.",
            reference = "QS. Al-Muzzammil (73): 4 dan Shahih Muslim (no. 798 tentang keutamaan belajar Al-Qur'an).",
            sourceNote = "Panduan kebiasaan belajar tanpa menghakimi.",
            linkedSurah = 73,
            estimatedMinutes = 3,
            badgeHint = "Kebiasaan",
            artPaletteIndex = 3
        )
    )

    fun byCategory(category: IslamicLearningCategory?): List<IslamicLearningTopic> =
        if (category == null) topics else topics.filter { it.category == category }

    fun byId(id: String): IslamicLearningTopic? = topics.firstOrNull { it.id == id }
}
