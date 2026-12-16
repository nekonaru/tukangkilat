# Changelog

Semua perubahan penting proyek ini didokumentasikan di file ini.

Format mengikuti [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), dan proyek ini mematuhi [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [8.26.5] - 2026-12-17

### Peningkatan

- **Layar kualitas admin.** Baris batas laju, versi API, dan jadwal kini berupa kartu berikon dengan keterangan yang mudah dibaca, tiap seksi menampilkan jumlahnya, status versi API berbahasa Indonesia dengan aksi hentikan hanya saat aktif, seksi kosong menjelaskan keadaannya, dan tombol simpan nonaktif sampai kode diisi.

## [8.26.4] - 2026-12-17

### Diperbaiki

- **Tarik saldo tidak lagi menutup aplikasi.** Layar pendapatan memakai key daftar yang sama untuk entri pendapatan dan penarikan, jadi penarikan pertama membuatnya crash. Key kini unik per daftar.
- **Crash serupa ditutup di layar lain.** Katalog, daftar chat, marketplace, trust center, ruang kerja tukang, kualitas admin, dan platform admin bisa mengalami crash key ganda yang sama begitu dua data berbagi id.

## [8.26.3] - 2026-12-17

### Peningkatan

- **Percakapan bernama.** Daftar chat tukang menampilkan nama konsumen dengan avatar inisial, pesan terakhir, waktu ringkas, dan lencana belum dibaca, bukan lagi id angka.
- **Daftar pekerjaan langsung.** Layar pelacakan pesanan konsumen menyegarkan checklist selagi teknisi bekerja (tiba, sedang bekerja, menunggu konfirmasi, kunjungan ulang, dilaporkan), jadi langkah yang selesai muncul tanpa membuka ulang pesanan.

## [8.26.2] - 2026-12-16

### Diperbaiki

- **Foto pendaftaran lebih jujur.** Di layar daftar tukang, unggahan yang gagal dulu tetap menampilkan pratinjau lokal sehingga terlihat seperti sudah terunggah. Pratinjau kini dihapus saat gagal. Foto KTP dan selfie yang sudah terunggah bisa diganti atau dihapus, kotak menampilkan status "Mengunggah...", dan foto yang terunggah lebih dulu tetap ditandai tersimpan walau pratinjaunya hilang.

## [8.26.1] - 2026-12-16

### Diperbaiki

- **Foto tidak lagi tampil ganda setelah diunggah.** Formulir pesanan menyimpan pratinjau lokal di samping salinan yang sudah terunggah, jadi gambar yang sama tampil dua kali dan satu thumbnail tidak bisa dihapus. Pratinjau lokal kini dihapus saat unggahan berhasil atau gagal, daftar foto dibersihkan dari duplikat, dan thumbnail yang masih diunggah menampilkan indikator proses.

### Peningkatan

- **Laporan admin.** Label status Bahasa Indonesia, hitungan di setiap tab, pull-to-refresh, konfirmasi sebelum menutup laporan, zoom foto, dan status proses per kartu.
- **Layanan admin.** Kolom pencarian, jumlah layanan di header, ikon layanan, tampilan kosong saat pencarian, dan pemilih keahlian saat membuat layanan.
- **Penyelesaian tukang.** Ringkasan pesanan, daftar persyaratan, penghitung karakter catatan, zoom foto bukti, getaran saat menandai uang tunai, dan tombol kirim sticky yang menjelaskan apa yang masih kurang.

## [8.26.0] - 2026-12-16

### Fitur baru

- **Pairing banyak HP.** Backend menyediakan halaman `/pair` berisi QR yang mengatur alamat server di HP lain (tautan `tukangkilat://server`), dialog server bisa menguji koneksi, Settings membagikan alamat lewat QR, dan `start-lan-server.bat` menyalakan tunnel Cloudflare gratis bila `cloudflared` terpasang, sehingga dua HP berbagi satu database.
- **Pin peta manual.** Formulir pesanan membuka pemilih peta yang pin-nya bisa diketuk atau digeser; titiknya disimpan sebagai alamat baru untuk pesanan itu.
- **Katalog lebih lengkap.** 18 layanan untuk listrik, pipa, dan AC, plus lebih banyak slot waktu.

### Peningkatan

- **Pembayaran bank menampilkan Virtual Account** dengan tombol salin; QRIS tetap untuk dompet digital dan tunai punya instruksinya sendiri.
- **Formulir pesanan.** Kalender bawaan aplikasi, slot server langsung dengan sisa kapasitas, dan header bagian berikon.
- **Settings.** Kartu status server, QR pairing, tautan Pusat Kepercayaan, dan FAQ yang bisa dicari.
- **Verifikasi admin.** Jumlah antrean, pull-to-refresh, chip keahlian, rating, konfirmasi setujui, dan status proses.
- **Pekerjaan tukang.** Bar progres langkah dan aksi utama ber-haptic.

## [8.25.19] - 2026-12-16

### Diperbaiki

- **Server LAN bisa jalan lagi.** `start-lan-server.bat` gagal dengan "DB_PASSWORD is required" karena database H2 lokal ditolak saat password kosong. H2 lokal kini menerima kredensial kosong, sementara PostgreSQL tetap wajib password asli.
- **Layar server lebih jelas.** Script menampilkan alamat Wi-Fi yang benar (bukan 169.254 atau `http://1:8080` yang terpotong), alamat siap pakai, akun demo, dan daftar periksa kegagalan berbahasa Indonesia. Database lama yang tidak cocok dipindah otomatis ke `data-lama-<tanggal>` alih-alih menghalangi, dan tidak pernah dihapus.

## [8.25.18] - 2026-12-16

### Peningkatan

- **Grafik admin berbasis sumbu.** Bar aktivitas harian kini tumbuh dari garis sumbu putus-putus menggantikan blok slot placeholder, dengan stub terbaca pada nilai nol.
- **Chip formulir beranimasi dan ekor chat.** Chip layanan dan tingkat kerusakan bertransisi warna dan ber-haptic saat dipilih, gelembung chat mendapat sudut ekor di sisi pengirim, baris pintasan beranda men-skala saat ditekan, dan chip filter notifikasi berlabel statis.

## [8.25.17] - 2026-12-15

### Peningkatan

- **CTA pesanan sticky.** Formulir pesanan kini mempertahankan estimasi total, petunjuk kontekstual, dan tombol lanjut terpasang di bar bawah saat formulir di-scroll.
- **Penyempurnaan grafik dan timeline.** Bar grafik kini bersudut atas membulat dan berdasar rata di garis sumbu, langkah status aktif berdenyut, dan pesan chat langsung beranimasi seperti chat pesanan.

## [8.25.16] - 2026-12-15

### Peningkatan

- **Penyempurnaan grafik dan timeline.** Bar grafik bersama lebih sempit dengan sudut dibatasi sehingga terbaca sebagai bar, bukan kapsul; slot aktivitas admin lebih lembut; langkah timeline aktif berdenyut halus dan langkah selesai muncul dengan pop.
- **Poles interaksi.** Tombol kirim chat men-skala dan ber-haptic saat ditekan, bar pencarian beranda terangkat saat fokus, PIN kunci aplikasi yang salah menggoyangkan dialog, dan bar online teknisi mendapat border tegas di kedua keadaan.

## [8.25.15] - 2026-12-15

### Peningkatan

- **Grafik terbaca jelas saat nol.** Bar aktivitas harian admin kini tumbuh di atas slot track yang terlihat dengan stub minimum, dan grafik batang bersama memakai track solid, garis sumbu, dan stub nol sehingga periode kosong tidak lagi tampak blank.
- **Poles notifikasi dan loading.** Notifikasi mendapat pull-to-refresh, animasi masuk item, dan transisi warna terbaca/belum dibaca; layar loading menampilkan badge merek berdenyut halus (statis saat reduce-motion); chip pilihan dan bar online teknisi beranimasi dengan haptic ringan pada toggle kunci.

## [8.25.14] - 2026-12-15

### Peningkatan

- **Grafik dan tanda tangan beranimasi.** Grafik batang admin tumbuh dengan bar membulat bertahap (nilai tertinggi disorot), dan goresan tanda tangan dihaluskan dengan ujung pena membulat di pratinjau maupun PNG tersimpan.
- **Hitung mundur tawaran dan poles pembayaran.** Tawaran teknisi menampilkan bar TTL beranimasi yang memerah menjelang kedaluwarsa dengan haptic saat menerima, metode pembayaran menganimasikan pilihan, pesanan mendukung pull-to-refresh, dan ikon sukses, kosong, dan error muncul dengan pop.
- **Garis bawah tab diperbaiki.** Rilis sebelumnya mewarnai seluruh baris tab oranye dan menyembunyikan labelnya; tab kini menampilkan garis bawah 3dp yang bersih di bawah tab aktif.

## [8.25.13] - 2026-12-15

### Peningkatan

- **Transisi layar.** Perpindahan antar tab bar bawah memakai fade-through, layar detail masuk dengan geseran shared-axis dan berbalik saat kembali (termasuk predictive back), dan bar bawah bergeser masuk dan keluar menggantikan kemunculan tiba-tiba.
- **Komponen bersama yang taktil.** Tombol, kartu, baris daftar, filter segmented, chip status, dan tab menganimasikan tekanan dan perubahan keadaan dari satu set token gerak, dengan haptic ringan pada aksi utama dan bintang penilaian. Blok login dan kartu layanan beranda masuk bertahap, dan semua animasi runtuh saat sistem mengurangi gerak.

## [8.25.12] - 2026-12-15

### Peningkatan

- **Marker dan atribusi peta.** Pin peta kini berwarna (oranye, hijau untuk rumah) menggantikan ikon platform putih, dan atribusi OpenStreetMap ditampilkan di peta. Uji tile gelap dibatalkan setelah terbukti memerlukan API key.

## [8.25.11] - 2026-12-15

### Peningkatan

- **Label aksesibilitas dilengkapi.** Toggle visibilitas password kini mengumumkan tampilkan atau sembunyikan dengan benar, switch menyebutkan apa yang dikendalikan, dan tombol hapus foto ulasan menjadi ikon tutup berlabel dengan target lebih besar. Terverifikasi pada font scale 1.3 tanpa clipping.

## [8.25.10] - 2026-12-15

### Peningkatan

- **Aksi utama selebar layar.** Tombol utama formulir dan pembayaran (lanjut pesanan, bayar, konfirmasi demo, selesai pekerjaan teknisi, kirim laporan, konfirmasi pencairan, lihat bukti) kini membentang selebar layar, bukan lagi selebar teksnya. Sapuan tema gelap pada layar utama tidak menemukan glitch.

## [8.25.9] - 2026-12-15

### Diperbaiki

- **Konfirmasi tanda tangan konsumen berfungsi.** Menyimpan tanda tangan selalu gagal karena kolom penyimpanan jauh lebih kecil daripada gambar tanda tangan asli. Data tanda tangan kini disimpan sebagai teks, dengan migrasi untuk instalasi lama, dan gambar tanda tangan hasil ekspor sesuai dengan yang digambar. Daftar migrasi backend dalam aplikasi diperbarui mengikuti.

### Peningkatan

- **Polish alur penyelesaian.** Signature pad memakai kanvas berborder dan tombol satu baris, tombol kirim penilaian selebar layar dengan tombol bintang berlabel, dan aksi pesan ulang di struk memakai ikon refresh bukan ikon bagikan.

## [8.25.8] - 2026-12-14

### Diperbaiki

- **Switch online teknisi menunggu izin.** Mengaktifkan online sebelumnya mengaktifkan teknisi sebelum izin lokasi diberikan, sehingga teknisi online tanpa lokasi dan tanpa tawaran masuk (disertai snackbar izin berulang). Teknisi kini online hanya setelah izin diberikan, dan tetap offline dengan penjelasan bila izin ditolak.

## [8.25.7] - 2026-12-14

### Diperbaiki

- **Teks composer chat terlihat lagi.** Composer chat pesanan memakai warna latar sebagai warna teks, sehingga teks ketikan praktis tak terlihat di kedua tema. Kini memakai token teks utama di permukaan kartu, dan field pencarian direct chat memakai komponen field bersama.

## [8.25.6] - 2026-12-14

### Diubah

- **Pasar dan kualitas kini terjangkau.** Menu akun mendapat baris Pasar dan Kualitas platform, dan panel admin mendapat kartu Pusat kendali, sehingga layar-layar itu tidak lagi yatim di balik callback yang tak terpakai.
- **Empty-state untuk tab daftar.** Tab daftar pusat kepercayaan, pusat kendali, pasar, dan commerce kini menampilkan empty-state yang proper beserta panduan alih-alih badan kosong.
- **Nominal terformat di semua layar.** Layar admin, konsumen, dan teknisi kini menampilkan rupiah dengan pemisah ribuan menggantikan angka mentah, baris kualitas terbaca dalam detik dan kata status biasa, dan konten kualitas memakai margin layar standar.
- **Filter pesanan admin bersama.** Chip filter pesanan admin kini memakai choice chip bersama dengan jarak standar.

## [8.25.5] - 2026-12-13

### Diperbaiki

- **Tawaran kedaluwarsa kini jelas mati.** Kartu tawaran yang masa penerimaannya habis kini menampilkan badge "Kedaluwarsa" dan menonaktifkan tombol terima, menggantikan countdown merah 00:00 dengan tombol yang masih bisa diketuk.

### Diubah

- **Aksi penutup selebar layar.** Layar pencarian, selesai, dan penilaian kini memakai tombol utama dan sekunder selebar konten seperti bagian aplikasi lainnya.

## [8.25.4] - 2026-12-13

### Diubah

- **Panduan form pemesanan.** Petunjuk di atas tombol kirim kini menyebutkan syarat pertama yang belum terpenuhi (deskripsi, jam kunjungan, atau alamat) alih-alih tombol nonaktif tanpa penjelasan.
- **Empty-state direct chat.** Percakapan kosong kini menampilkan ikon di tengah dengan ajakan pesan pertama alih-alih ruang kosong.
- **Kebenaran grafik.** Label batang grafik tampil utuh (label ketepatan sebelumnya terpotong), nilai nol terbaca sebagai slot kosong, pembaca layar mendengar label beserta nilainya, dan tombol kirim register kini selebar form.

## [8.25.3] - 2026-12-13

### Diperbaiki

- **Crash cold-start sesi kedaluwarsa.** Meluncurkan ulang aplikasi setelah token akses kedaluwarsa menyebabkan crash 401 tak tertangani alih-alih kembali ke layar login. Pemuatan refresh layar kini berjalan sekuensial dengan penanganan pembatalan yang benar, dan 401 membersihkan sesi secara bersih.

### Diubah

- **Penyempurnaan empty-state dan penjaga.** Tab langganan menampilkan empty-state yang proper, aksi massal notifikasi nonaktif saat daftar kosong, dan pemblokiran jadwal tetap nonaktif sampai tanggal dan slot diisi.

## [8.25.2] - 2026-12-13

### Diubah

- **Perbaikan katalog dan pencarian.** Bagian filter katalog kini memakai margin layar standar dengan kartu layanan berborder, harga berformat ribuan, rating nol terbaca "Belum ada rating", dan pencarian teknisi memfilter secara langsung saat mengetik.
- **Tab konsisten di semua layar.** Dompet, pekerjaan, laporan, workbench, commerce, marketplace, trust, ops, economy, dan layar tab admin kini memakai tab underline bersama, layar akar tidak lagi menampilkan panah kembali yang menyesatkan, dan segmen terpilih pada segmented control tetap terlihat di mode gelap.
- **Menu teknisi bergrup.** Pintasan beranda teknisi menjadi baris ikon dalam grup berjudul, kartu ringkasan harian tingginya sama, dan chip status teknisi terbaca dari sudut pandang teknisi ("Kamu ditugaskan", "Kamu berangkat").
- **Aksi destruktif lebih aman.** Keluar akun pada layar konsumen, teknisi, dan admin kini meminta konfirmasi terlebih dahulu, dan penarikan saldo serta penukaran poin nonaktif bila saldo atau poin tidak mencukupi.

## [8.25.1] - 2026-12-12

### Diubah

- **Label di semua form yang tersisa.** Dialog promo dan layanan admin, koordinat alamat, alasan pembatalan, kode promo, komentar penilaian, dan field password teknisi kini mempertahankan label di atas field.
- **Kartu kustom berborder.** Kartu daftar admin dan teknisi yang dibangun manual kini memakai border halus yang sama dengan kartu bersama.
- **Field pencarian dan deskripsi bernama.** Deskripsi pesanan dan laporan, catatan penyelesaian, pencarian teknisi, dan pencarian pesanan menyebutkan tujuannya untuk TalkBack dan kontrol suara tanpa menggandakan judul yang terlihat.

## [8.25.0] - 2026-12-12

### Diubah

- **Redesain clean modern.** Seluruh aplikasi kini memakai satu sistem visual: kartu datar berborder halus menggantikan bayangan campuran, field dan tombol seragam 12dp, kartu 16dp, chip pill, skala tipografi lebih tenang, dan oranye hanya untuk aksi utama serta status aktif.
- **Menu pengaturan dan akun bergrup.** Pengaturan dan kedua layar akun disusun menjadi grup berjudul berisi baris ikon dengan subjudul (tema kini segmented control, keluar akun berdiri sendiri sebagai aksi destruktif), dan baris Tentang duplikat yang membuka Pengaturan dihapus.
- **Form berlabel.** Field login, daftar, dan pendaftaran teknisi mempertahankan label di atas field (placeholder kini menjadi contoh), dan dialog akun memakai field berlabel yang sama.
- **Status dan tab standar.** Setiap kartu pesanan menampilkan chip status yang sama menggantikan teks status mentah berwarna, daftar pesanan memakai tab underline, dan semua dialog memakai radius sheet 24dp.

### Diperbaiki

- **Dukungan pembaca layar untuk kontrol baru.** Label field tetap terasosiasi dengan inputnya untuk TalkBack dan kontrol suara, kontrol tema segmented mengumumkan tab terpilih dengan target sentuh 48dp, dan baris FAQ memenuhi target sentuh yang sama.

## [8.24.0] - 2026-12-12

### Diperbaiki

- **Ekspor database plaintext dihapus.** Panel admin menawarkan ekspor/impor zip database lokal tanpa enkripsi di samping cadangan terenkripsi. Dua entri itu dihapus: snapshot kini hanya keluar perangkat lewat cadangan berkata sandi (AES-GCM), dan hanya cadangan terenkripsi yang bisa dipulihkan. Mesin snapshot itu sendiri kini internal saja.

## [8.23.0] - 2026-12-11

### Diperbaiki

- **Secret JWT lokal terenkripsi saat diam.** Secret penandatanganan backend tertanam sebelumnya tersimpan plaintext di preferences; kini memakai cipher AES-GCM Android KeyStore yang sama dengan token sesi, memigrasikan instalasi lama tanpa membatalkan sesi.
- **Prosesor langganan mati dihapus.** Jalur perpanjangan kedua yang tidak berbayar dan tanpa pemanggil (membuat order yang memblokir pesanan baru) dihapus; jalur scheduler yang membayar dari dompet menjadi satu-satunya.

## [8.22.0] - 2026-12-11

### Diperbaiki

- **Teks tak terlihat diperbaiki di semua layar.** Tombol, chip, kartu, dan dialog di layar konsumen, teknisi, dan admin memakai warna latar sebagai warna teks (kontras 1.0:1), sehingga label hilang di kedua tema. Semua layar kini memakai token teks semantik (on-surface, on-primary, on-cream, on-error) dan lolos unit test kontras WCAG AA di tema terang dan gelap.
- **Oranye di permukaan terang digelapkan.** Ikon dan teks aksen yang memakai oranye primary mentah (2.7:1 di atas putih) kini memakai nada aksen lebih gelap, termasuk roda jam, bintang, tab, dan slider.

## [8.21.0] - 2026-12-11

### Diperbaiki

- **Race dompet tidak bisa menghilangkan uang.** Perubahan saldo mengunci baris dompet, jadi kredit dan debit bersamaan tidak lagi saling menimpa.
- **Escrow dibayar tepat satu kali.** Pelepasan dan refund kini mengklaim status payout secara atomik dan saling menolak: pesanan yang direfund tidak pernah dilepas, dan escrow yang sudah dilepas tidak bisa direfund lagi.
- **Perpanjangan langganan gagal tidak lagi menjebak konsumen.** Saat perpanjangan tidak bisa dibayar dari dompet, pesanan belum dibayarnya dibatalkan, bukan memblokir semua pesanan baru.
- **Pembayaran tertunda ganda dicegah.** Panggilan bayar bersamaan diserialkan pada baris pesanan, jadi satu pesanan punya maksimal satu pembayaran menunggu.
- **Konfirmasi demo atomik.** Transisi status yang ditolak kini ikut membatalkan baris pembayaran, bukan meninggalkannya berstatus lunas.
- **Dispatcher tidak bisa menawarkan dua kali.** Pembuatan tawaran mengunci baris pesanan dan memeriksa ulang, jadi dua putaran dispatch tidak bisa menawarkan satu pesanan ke dua teknisi.
- **Race username mengembalikan 409.** Pendaftaran bersamaan dengan username yang sama berakhir konflik rapi, bukan error server.

## [8.20.0] - 2026-12-10

### Diubah

- **Tanggal konsisten.** Pembayaran dan struk menampilkan `dd MMM yyyy`, bukan tanggal ISO mentah.

### Diperbaiki

- **Judul struk jujur.** Struk yang muncul tepat setelah pembayaran menulis "Pembayaran berhasil"; hanya pesanan yang sudah selesai yang menulis "Pesanan selesai".

## [8.19.0] - 2026-12-09

### Diperbaiki

- **Deep link membuka layarnya.** Tautan tukangkilat:// kini dirutekan lewat graph navigasi, bukan berhenti di layar awal.

## [8.18.0] - 2026-12-09

### Diperbaiki

- **Severity sampai ke server.** Tingkat kerusakan yang dipilih di form pesanan tidak lagi hilang.
- **Pembatalan mengembalikan uang.** Pesanan yang dibatalkan, auto-cancel, dan sengketa yang disetujui mengembalikan uang ke dompet konsumen dan membalik ledger escrow.
- **Pesanan negosiasi.** Pesanan dari proposal dimulai belum dibayar (tunai saat selesai), bukan seolah lunas.
- **Penutupan laporan admin.** Menutup laporan melepas uang tahanan ke teknisi.
- **Estimasi tawaran.** Estimasi pendapatan memakai komisi nyata pesanan.
- **Guard pembayaran tertunda.** Pesanan yang dibatalkan tidak lagi memulihkan pembayaran tertunda.
- **Pemulihan tanda tangan.** Layar konfirmasi mengingat tanda tangan yang sudah ada.

## [8.17.0] - 2026-12-09

### Diubah

- **Beban diam lebih rendah.** Koneksi langsung menunggu sinyal tutup, bukan bangun tiap 500 ms.
- **Daftar beranimasi.** Pesan chat dan kartu pesanan beranimasi saat item muncul atau hilang.
- **Tarik untuk muat ulang.** Beranda bisa disegarkan dengan gestur tarik.

## [8.16.0] - 2026-12-09

### Diubah

- **Kerja latar berhenti.** Polling status pesanan, pembaruan lokasi teknisi, dan hitung mundur tawaran berhenti saat aplikasi di latar belakang.

## [8.15.0] - 2026-12-09

### Diperbaiki

- **Ketuk notifikasi.** Mengetuk pengingat pesanan membuka pesanan tersebut, bukan layar beranda.

## [8.14.0] - 2026-12-09

### Diubah

- **Daftar lebih mulus.** Daftar lazy yang tersisa memakai key stabil sehingga item dipakai ulang, bukan dibangun ulang.
- **Layar cache lebih cepat.** Tabel cache Room mendapat indeks untuk query pengurutannya.
- **Gambar lebih mulus.** Coil memakai crossfade secara default.

## [8.13.0] - 2026-12-09

### Diubah

- **Request lebih cepat.** Token sesi yang sudah didekripsi disimpan di memori, jadi setiap request HTTP dan pemuatan gambar tidak lagi melakukan dekripsi Keystore.

## [8.12.0] - 2026-12-09

### Ditambahkan

- **Pemulihan pembayaran tertunda.** Membuka lagi layar pembayaran melanjutkan transfer, QR, dan hitung mundur.

### Diubah

- **Polling di latar belakang.** Polling chat, pembayaran, dan pencarian berhenti saat aplikasi di latar belakang.

### Diperbaiki

- **Pembayaran idempoten.** Menekan bayar dua kali mengembalikan pembayaran yang sama, dan percobaan kedaluwarsa diganti.
- **Pesanan aktif di beranda.** Pesanan cache memakai prioritas yang sama dengan data baru.

## [8.11.0] - 2026-12-08

### Diperbaiki

- **Waktu chat.** Pesan langsung menampilkan jam dan menit, bukan potongan string ISO.
- **Perataan foto sendiri.** Foto yang kamu kirim sejajar dengan sisi pesanmu.
- **Indikator mengetik.** Event masuk tidak lagi tertahan selama indikator ditampilkan.
- **Pesanan aktif di beranda.** Pesanan yang sedang berjalan ditampilkan sebelum yang belum dibayar.
- **Waktu penarikan.** Riwayat penarikan menampilkan tanggal dan jam yang terbaca.

## [8.10.0] - 2026-12-08

### Diubah

- **Caption konsisten.** Tidak ada teks di bawah 11sp.
- **Padding layar seragam.** Satu token `TKSpacing.Screen` menggantikan nilai 18dp yang tersebar.
- **Tombol nyaman.** Tombol mentah yang kecil kini punya target sentuh 48dp.

### Diperbaiki

- **Teks panjang.** Label yang terpotong diakhiri ellipsis, bukan dipotong begitu saja.

## [8.9.0] - 2026-12-08

### Diubah

- **Kartu demo dihapus.** Layar login tidak lagi menampilkan akun demo.
- **Visibilitas password.** Layar daftar bisa menampilkan atau menyembunyikan password.

### Diperbaiki

- **App lock admin.** Admin tidak lagi diminta PIN, pemeriksaan lock yang gagal menawarkan coba lagi atau keluar, dan dialog PIN punya jalan keluar.

## [8.8.0] - 2026-12-08

### Diubah

- **Indeks query panas.** Sesi, pesanan, pesan dan pembayaran mendapat indeks komposit untuk filter tersering.
- **State UI stabil.** Layar utama ditandai immutable agar Compose melewati recomposition yang tidak perlu.

## [8.7.0] - 2026-12-08

### Diubah

- **UI lebih ringan.** Layar berhenti mengumpulkan state saat aplikasi di latar belakang, dan format angka memakai locale eksplisit.
- **Build lebih cepat.** Configuration cache Gradle diaktifkan.
- **Daftar pesanan lebih murah.** Nama layanan dimuat sekali per daftar, bukan satu query per pesanan.

### Diperbaiki

- **Nol error lint.** Pemeriksaan izin, DSL deep link publik, aturan backup, guard API, dan kode mati diperbaiki.
- **Penanganan keyboard.** Layar form menyesuaikan ukuran saat keyboard muncul.
- **Form pesanan.** Pemuatan slot sisa dihapus dan jam yang sudah lewat ditolak.

## [8.6.0] - 2026-12-08

### Ditambahkan

- **Foto di chat pesanan.** Pesan pesanan dapat membawa lampiran foto.
- **Kartu transaksi belum dibayar di beranda.** Bayar atau batalkan langsung dari beranda.

### Diubah

- **Pemilih jam bisa di-scroll.** Roda jam dan menit menggantikan dial jam, dengan ringkasan jadwal Bahasa Indonesia.
- **Saldo teknisi dari dompet.** Pendapatan dan penarikan memakai saldo dompet.

## [8.5.0] - 2026-12-08

### Ditambahkan

- **Panduan akun demo.** Layar login menampilkan semua akun demo dengan tombol isi otomatis dan PIN app lock demo.
- **Hapus pesan.** Foto chat bisa dihapus oleh pengirimnya dan seluruh percakapan bisa dibersihkan.

### Diubah

- **Pusat kepercayaan kembali di menu akun**, dengan pintasan ke PIN demo.

## [8.4.0] - 2026-12-07

### Ditambahkan

- **Alur pembayaran nyata.** Transfer simulasi dikonfirmasi di aplikasi, lalu ditahan sampai pekerjaan divalidasi.
- **Chat foto.** Pesan langsung dapat membawa lampiran foto.
- **Validasi pekerjaan.** Konsumen menandatangani sebelum teknisi dibayar.

### Diubah

- **Satu transaksi belum dibayar.** Pesanan baru diblokir sampai transaksi lama dibayar atau dibatalkan.
- **Jam kunjungan manual.** Tanggal memakai kalender, jam dan menit memakai pemutar roda.

### Diperbaiki

- **Biaya struk.** Biaya jasa dan kunjungan kini terbaca di struk.

## [8.3.10] - 2026-12-06

### Diperbaiki

- **Diagnostik wajib admin.** Diagnostik sistem tidak lagi publik dalam mode apa pun.
- **Batas unggah.** Unggahan foto pendaftaran dibatasi per perangkat.

## [8.3.9] - 2026-12-05

### Diperbaiki

- **Keamanan token WebSocket.** Koneksi langsung mengirim token lewat header Authorization, bukan URL, dan origin browser yang tidak tepercaya ditolak.

## [8.3.8] - 2026-12-05

### Diperbaiki

- **Kepercayaan server.** HTTP biasa hanya diterima untuk server jaringan lokal, dan token autentikasi hanya dikirim ke host server yang dikonfigurasi.

## [8.3.7] - 2026-12-05

### Diperbaiki

- **Token akses terikat sesi.** Token akses berhenti berlaku setelah semua refresh token akun dicabut.

## [8.3.6] - 2026-12-05

### Ditambahkan

- **Layar terlindungi.** Layar pembayaran, struk, dan pusat kepercayaan memblokir tangkapan layar dan disembunyikan dari thumbnail aplikasi terakhir.

## [8.3.5] - 2026-12-05

### Diperbaiki

- **Impor database lebih aman.** Memulihkan cadangan tidak lagi memulihkan token, OTP, app lock, perangkat tepercaya, atau peran subadmin, dan admin lokal mempertahankan kredensialnya sendiri.

## [8.3.4] - 2026-12-05

### Diperbaiki

- **Pencabutan token.** Pengguna yang dinonaktifkan atau perubahan peran ditolak pada permintaan berautentikasi berikutnya.

## [8.3.3] - 2026-12-04

### Diubah

- **Binding API mati dihapus.** Aplikasi tidak lagi mendeklarasikan 45 binding Retrofit yang tidak memiliki pemanggil.

## [8.3.2] - 2026-12-04

### Ditambahkan

- **Peringatan dependensi.** Dependabot memeriksa Gradle dan GitHub Actions setiap minggu.

### Diubah

- **Konfigurasi backend ketat.** `DB_PASSWORD` dan `JWT_SECRET` wajib; data demo mati secara default.

## [8.3.1] - 2026-12-03

### Diubah

- **Teks lebih jelas.** Label kecil tidak lagi terlalu kecil, dan teks panjang menampilkan ellipsis, bukan terpotong.

### Diperbaiki

- **Penandatanganan rilis lebih aman.** Build rilis bertanda tangan kini mewajibkan nilai penandatanganan eksplisit, bukan fallback diam-diam atau artefak tanpa tanda tangan.

## [8.3.0] - 2026-12-03

### Ditambahkan

- Ekspor buku besar CSV tersedia dari layar administrasi pasar.

### Diubah

- Integrasi akhir rancangan v8: tampilan, alur pesanan, dan harga tersambung menyeluruh.

## [8.2.0] - 2026-11-30

### Ditambahkan

- Tingkat kerusakan: ringan, sedang, dan berat dengan pengali harga yang transparan.

### Diubah

- Form pesanan menampilkan rincian biaya sebelum checkout.
- Kerusakan berat menaikkan biaya jasa agar harga sesuai tingkat kesulitan.

## [8.1.0] - 2026-11-30

### Ditambahkan

- Tombol batal pesanan langsung dari layar pembayaran.

### Diubah

- Setelah pembayaran, aplikasi membuka struk dengan tombol pesan lagi, bukan layar pencarian yang lama.
- Loading punya label jelas dan tombol coba lagi setelah batas waktu.
- Jam kunjungan yang dipilih ditampilkan sebagai ringkasan tetap dan menyembunyikan pilihan slot.

## [8.0.0] - 2026-11-30

### Diubah

- Mengganti aksen kuning dengan oren hangat di seluruh design system.
- Meningkatkan kontras teks dan memisahkan warna teks aksen dari permukaan aksen.
- Memperbesar ukuran teks tubuh dan menambah jarak baris agar lebih nyaman dibaca.
- Memperbaiki warna teks tombol agar tetap jelas pada tombol terisi dan berbatas.

## [7.3.0] - 2026-11-29

### Ditambahkan

- Endpoint dan tampilan diagnostik lokal dengan jumlah pengguna, pesanan, dompet, buku besar, dan chat.
- Migrasi V24 menambahkan indeks kualitas akhir dan ikut dalam ekspor/impor.

### Diubah

- Konsolidasi akhir rancangan v7.

## [7.2.0] - 2026-11-29

### Diubah

- Beli bersama mencatat satu keanggotaan per pengguna dan mencegah gabung ganda.
- Perangkat yang tidak terpercaya memerlukan OTP saat masuk.
- Jadwal terjadwal menjalankan tugas perawatan sesuai nama dan kodenya.
- Jadwal cadangan bisa menghasilkan artefak teks portabel.
- Migrasi V23 menambahkan kolom keanggotaan dan perangkat, masuk ekspor/impor.

## [7.1.0] - 2026-11-29

### Diubah

- Penarikan, cashback, cicilan, hadiah, dan tip kini menghasilkan entri buku besar.
- Rekonsiliasi dompet membandingkan saldo tersimpan dengan jumlah transaksi.
- Invoice pesanan tersedia sebagai teks dari aplikasi.
- Pengguna bisa melihat riwayat buku besar; admin bisa mengekspornya ke CSV dengan filter.
- Migrasi V22 menambahkan indeks buku besar dan ikut dalam ekspor/impor.

## [7.0.0] - 2026-11-29

### Diubah

- **Enkripsi chat simulasi**: pesan langsung dienkripsi lokal dengan kunci dari pasangan percakapan dan didekripsi saat dibaca.
- **Pesan tersemat** bisa ditandai kedua pihak dan muncul di atas percakapan.
- **Pencarian chat** menyaring pesan dalam percakapan.
- **Template teknisi** bisa disisipkan langsung ke draf chat.
- **Ekspor chat** menghasilkan riwayat teks biasa.
- **Sinyal mengetik** dikirim ke lawan bicara.
- **Jam tenang** menekan notifikasi chat pada rentang yang diatur.
- Migrasi V21 menambahkan kolom dan indeks chat, masuk ekspor/impor.

## [6.3.0] - 2026-11-29

### Ditambahkan

- Grafik batang native berbasis Canvas untuk tren pesanan mingguan dan reputasi teknisi, tanpa library grafik.
- Tes migrasi yang memastikan semua migrasi terpasang dan tabel utama ada.

### Diubah

- Penguatan akhir rancangan v6: fitur yang sudah ada tersambung, ditegakkan, dan diverifikasi menyeluruh.
- Migrasi V20 menambahkan indeks kualitas dan ikut dalam ekspor/impor.

## [6.2.0] - 2026-11-29

### Diubah

- **Kunci aplikasi** ditegakkan saat aplikasi dibuka dengan PIN yang diatur.
- **Batas laju** kini melindungi endpoint login sesuai aturan admin.
- **Kebijakan retensi** menghapus baris lama yang memenuhi syarat dari jadwal perawatan.
- **SOS** mengirim notifikasi ke admin lewat pusat notifikasi aplikasi.
- **Operasi sinkronisasi** menerapkan antrean dengan aturan server menang yang terdokumentasi.
- **Versi API** bisa dinonaktifkan; `/v2/health` mengembalikan tidak ditemukan saat v2 nonaktif.
- Migrasi V19 menambahkan indeks kendali dan ikut dalam ekspor/impor.

## [6.1.0] - 2026-11-29

### Diubah

- **Top up otomatis** dijalankan dari jadwal perawatan dengan entri buku besar seimbang.
- **Tip** memindahkan dana dari dompet konsumen ke teknisi dan tercatat di buku besar.
- **Referral** memberi reward level 2 untuk pengajak dari pengajak.
- **Jadwal penarikan** memberlakukan minimum penarikan.
- **Pendapatan dan penarikan teknisi** memakai tarif komisi yang tersimpan pada pesanan.
- **Izin kerja** diterbitkan saat tiba dan wajib ada sebelum mulai bekerja.
- **Check-in** menerima URL foto bukti.
- **Checklist** menghasilkan skor kualitas bila semua langkah selesai.
- Migrasi V18 menambahkan kolom dan indeks penghubung serta ikut dalam ekspor/impor.

## [6.0.0] - 2026-11-29

### Diubah

- **Checkout memakai estimasi**: diskon paket, voucher, tier, dan surge kini masuk ke total pesanan nyata.
- **Flash sale** diterapkan saat pesanan dibuat dan kuota berkurang secara atomik.
- **Aturan komisi** dipilih per layanan dan disimpan pada pesanan; pendapatan teknisi memakai tarif tersebut.
- **Prioritas keanggotaan** ikut menentukan peringkat dispatch.
- **Langganan** membuat pesanan dan membayarnya dari dompet otomatis, lalu jeda bila saldo kurang.
- **Alert harga** mengirim notifikasi ke pusat notifikasi saat harga target tercapai.
- **Kode promo dari deep link** membuka katalog dengan kode sudah terisi pada estimasi.
- **Buku besar berpasangan ganda** mencatat pendapatan, komisi, refund, dan kompensasi SLA otomatis.
- Migrasi V17 menambahkan kolom dan indeks penghubung serta ikut dalam ekspor/impor.

## [5.3.0] - 2026-11-28

### Ditambahkan

- **Sinkronisasi offline**: antrean operasi dengan deteksi konflik server menang dan aksi sinkron manual.
- **Kunci chat simulasi**: pembuatan kunci lokal dengan sidik jari untuk alur enkripsi demo.
- **Widget**: widget beranda yang bisa diatur per pengguna.
- **Kualitas platform admin**: batas laju, versi API, dan kendali jadwal terjadwal.
- Migrasi V16 mendukung tabel baru dan ikut dalam ekspor serta impor.
- Konsolidasi akhir rancangan v5.

## [5.2.0] - 2026-11-28

### Ditambahkan

- **Reputasi teknisi**: rincian kualitas, respons, ketepatan, dan kepuasan.
- **Sertifikasi**: pemantauan masa berlaku dan ujian simulasi untuk memperbarui status.
- **Akademi**: kursus dengan progres dan hadiah poin loyalitas.
- **Toko peralatan**: alat yang dibeli memakai poin loyalitas.
- **Tim dan pembantu**: membuat tim serta menambahkan pembantu yang disetujui.
- **Heatmap ketersediaan** dan **izin kerja digital** untuk pekerjaan lapangan.
- **Alat ekonomi**: perkiraan pendapatan, simulasi pajak, jadwal penarikan, skor kualitas, dan toko yang bisa diubah.
- Migrasi V15 mendukung tabel baru dan ikut dalam ekspor serta impor.

## [5.1.0] - 2026-11-27

### Ditambahkan

- **Pasar dinamis**: paket buatan sendiri, flash sale, beli bersama, dan lelang pekerjaan dengan penerimaan oleh konsumen.
- **Hadiah dan reward**: kartu hadiah yang masuk dompet, toko poin loyalitas, dan tip setelah pekerjaan selesai.
- **Wishlist dan alert harga**: layanan tersimpan, harga target, dan pemicuan alert otomatis dari jadwal perawatan.
- **Riwayat harga**: titik harga yang tercatat per layanan.
- **Perdagangan admin**: ringkasan pasar, aturan komisi, buku besar, dan pembuatan flash sale.
- Migrasi V14 mendukung tabel baru dan ikut dalam ekspor serta impor.

## [5.0.0] - 2026-11-27

### Ditambahkan

- **Pusat kepercayaan**: perangkat terpercaya, sesi aktif dengan pencabutan, notifikasi login, persetujuan, dan pemblokiran pengguna.
- **Kunci aplikasi**: PIN perangkat dengan pembatasan percobaan dan penguncian sementara.
- **Verifikasi dua langkah simulasi**: kode sekali pakai yang dibuat lokal dengan masa berlaku.
- **Sinyal darurat**: SOS dari konsumen atau teknisi dengan antrean penyelesaian admin.
- **Kode kunjungan aman**: kode verifikasi untuk pesanan terjadwal.
- **Kontrol privasi**: ringkasan data pribadi, ekspor JSON, dan penghapusan data privasi lokal.
- **Kepercayaan admin**: antrean SOS, insiden dengan runbook, peran sub-admin, kebijakan retensi, dan jadwal cadangan.
- Migrasi V13 mendukung tabel baru dan ikut dalam ekspor serta impor.

## [4.3.0] - 2026-11-27

### Ditambahkan

- **Deep link**: `tukangkilat://order/{id}`, `tukangkilat://chat/{peer}`, dan `tukangkilat://promo/{code}` membuka layar yang sesuai langsung.
- **Endpoint info server**: status, mode, versi, dan jumlah migrasi tampil di Pengaturan.
- **FAQ dari server**: Pengaturan bisa memuat halaman FAQ yang bisa diubah dari backend.
- **Konsolidasi akhir**: seluruh gelombang v4 untuk katalog, perdagangan, teknisi, platform, dan kualitas kini dirilis.

## [4.2.0] - 2026-11-27

### Ditambahkan

- **Ringkasan platform**: pengguna, pesanan, pendapatan, sengketa terbuka, pelanggaran SLA, dan ulasan dilaporkan dalam satu layar.
- **Feature flag**: sakelar per peran yang bisa dibaca aplikasi lewat endpoint publik.
- **Halaman konten**: FAQ dan informasi lain yang bisa diubah, dengan endpoint baca publik.
- **Siaran terjadwal**: pengumuman bertarget peran yang dikirim otomatis pada waktu tertentu.
- **Moderasi ulasan**: konsumen bisa melaporkan ulasan; admin bisa menyembunyikan atau menolak laporan.
- **Kebijakan dan pelanggaran SLA**: target yang bisa diatur, deteksi otomatis, dan kompensasi dompet simulasi.
- **Catatan admin dan laporan mingguan**: catatan internal dan ringkasan mingguan otomatis.
- Migrasi V12 mendukung tabel baru dan ikut dalam ekspor serta impor.

## [4.1.0] - 2026-11-27

### Ditambahkan

- **Dokumen teknisi**: unggah KTP, sertifikat, dan dokumen lain dengan tanggal kedaluwarsa serta verifikasi admin.
- **Wilayah layanan**: menentukan area cakupan atau area pengecualian. Dispatcher melewati lokasi yang dikecualikan.
- **Aturan terima otomatis**: menerima tawaran di atas batas harga dengan batas jarak tertentu.
- **Rencana rute**: pekerjaan hari ini diurutkan berdasarkan jarak dari lokasi terakhir teknisi.
- **Check-in dan check-out**: kedatangan hanya dalam radius 500 meter dari alamat pekerjaan.
- **Material dan biaya**: mencatat barang yang dipakai per pesanan.
- **Badge dan level**: badge dari jumlah pekerjaan, rating, dan tingkat penerimaan tawaran.
- **Template chat, pengajuan libur, jurnal kerja, dan checklist peralatan** untuk operasional harian.
- **Statistik performa**: waktu respons, waktu selesai, tingkat pembatalan, dan progres level.
- Migrasi V11 mendukung tabel baru dan ikut dalam ekspor serta impor.

## [4.0.0] - 2026-11-27

### Ditambahkan

- **Katalog layanan**: pencarian, filter keahlian, harga, rating, urutan, kategori, dan paket bundling.
- **Estimasi harga**: menghitung biaya jasa, kunjungan, surge jam sibuk, diskon paket, promo, voucher, dan diskon member sebelum memesan.
- **Pembayaran dompet**: bayar pesanan dari saldo dengan cashback, batas harian, dan top up otomatis.
- **Tier loyalitas**: Silver, Gold, dan Platinum dengan diskon, prioritas, dan gratis kunjungan.
- **Voucher dan referral**: voucher dari admin, kode referral, dan poin reward untuk kedua pihak.
- **Cicilan**: paket 3 dan 6 bulan simulasi dengan catatan pembayaran.
- **Kontrol langganan**: jeda, lanjut, dan lewati tanggal berikutnya.
- **Interaksi ulasan**: vote membantu dan balasan teknisi.
- **Tambahan pesanan**: tanda tangan digital, checklist pekerjaan bertahap dengan foto bukti, dan pengajuan refund dengan keputusan admin.
- **Preferensi pengguna**: tema, bahasa, ukuran teks, pengurangan animasi, jam tenang, dan antrean aksi offline tersimpan per pengguna.
- Migrasi V10 mendukung semua tabel baru dan ikut dalam ekspor serta impor.

## [3.1.0] - 2026-11-27

### Ditambahkan

- **Pengingat pesanan**: notifikasi satu jam sebelum jadwal kunjungan, dengan izin notifikasi Android 13.
- **Foto ulasan**: konsumen bisa melampirkan sampai lima foto pada penilaian; teknisi melihatnya dengan pratinjau layar penuh di ruang kerja.
- **Jadwal online otomatis**: teknisi menentukan jendela online mingguan; jadwal perawatan mengubah status online pada hari yang dijadwalkan.
- **Penanda pesan belum dibaca**: daftar pesan langsung menampilkan jumlah belum dibaca dan membuka percakapan menandainya sebagai dibaca.
- **Moderasi chat**: pengguna bisa melaporkan pesan langsung; admin bisa menyembunyikan pesan atau menolak laporan.
- **Ekspor CSV**: admin bisa membagikan pesanan dan transaksi dompet sebagai berkas CSV.
- **Cadangan terenkripsi**: admin bisa mengekspor dan memulihkan database dengan AES-GCM dan kata sandi (PBKDF2, 120000 iterasi).
- **Unggah portofolio bersamaan**: teknisi bisa menambahkan sampai lima foto portofolio sekaligus.

### Diubah

- Ekspor database sekarang mencakup tabel V6 sampai V9. Arsip versi 2 dan versi 3 tetap bisa diimpor.
- Detail pesanan menampilkan hitung mundur SLA menuju jam mulai yang dijadwalkan.

## [3.0.0] - 2026-11-27

### Ditambahkan

- **Dompet dan poin konsumen**: top up simulasi, riwayat saldo, poin loyalitas, dan penukaran poin.
- **Langganan layanan**: paket berulang dengan interval, tanggal mulai, jadwal berikutnya, dan pembatalan. Langganan yang jatuh tempo membuat pesanan otomatis dari jadwal perawatan.
- **Ruang kerja teknisi**: blokir jadwal, portofolio foto, statistik performa, dan rekening pencairan. Dispatcher melewati teknisi yang diblokir pada tanggal tersebut.
- **Pusat kendali admin**: penyelesaian sengketa dengan refund simulasi, log audit, pengumuman yang tampil untuk semua pengguna, konfigurasi sistem yang bisa diubah, dan papan peringkat teknisi.
- Migrasi V6, V7, dan V8 mendukung fitur baru dan ikut dalam ekspor serta impor database.

### Diubah

- Pengumuman tampil di pusat notifikasi.
- Layar baru mengikuti design system dan animasi masuk yang sudah ada.

## [2.21.0] - 2026-11-26

### Ditambahkan

- **Pembayaran QR asli**: transfer bank dan dompet digital kini menghasilkan QR yang bisa dipindai dengan payload bergaya EMVCo QRIS dan checksum CRC. Sepuluh bank nasional dan lima dompet digital bisa dipilih sebelum membayar.
- **Teknisi sekitar**: direktori teknisi kini memakai alamat konsumen sebagai titik acuan dan menampilkan jarak. Setiap kartu punya tombol chat langsung.
- **Negosiasi langsung**: konsumen dan teknisi bisa berchat tanpa pesanan. Teknisi bisa mengirim penawaran harga beserta layanan, tanggal, dan jam; konsumen menerima atau menolak dari tab Chat. Penerimaan membuat pesanan dengan harga hasil negosiasi.
- **Pratinjau foto**: pendaftaran teknisi menampilkan foto KTP dan selfie yang dipilih dengan pratinjau yang bisa diperbesar, dan form pemesanan menampilkan foto lokal sebelum diunggah.
- **Jam pilihan konsumen**: form pemesanan memiliki pemilih jam selain slot bawaan.

### Diubah

- Migrasi V5 menambahkan tabel `direct_messages` dan `proposals`; keduanya ikut tercakup dalam ekspor dan impor database.
- Layar negosiasi baru memakai animasi masuk standar, dan QR pembayaran muncul dengan transisi halus.

## [2.20.0] - 2026-11-26

### Diubah

- **Startup lebih cepat**: hash password demo dihitung sebelumnya, bukan lima kali BCrypt cost 12 di dalam layar pemuatan. Akun sistem untuk unggahan pendaftaran kini dibuat hanya saat dibutuhkan.
- **Request lebih ringan**: kunci AndroidKeyStore disimpan sekali, interceptor hanya membaca access token, dan alamat server di-cache untuk gambar. Ini menghilangkan pembacaan KeyStore dan dekripsi berulang per request.
- **Lebih native**: pengguna reduced motion tidak lagi mendapat animasi skeleton berkelanjutan, formater waktu dipindah keluar komposisi, geocoding berjalan di luar utas utama, dan collector pembayaran serta akun tidak menumpuk saat dimuat ulang.

### Diperbaiki

- Pesanan kini bisa dibatalkan setelah teknisi ditemukan, dan teknisi bisa dilepaskan kembali ke pencarian dari layar.
- Penutupan laporan tidak lagi menggantung pesanan konsumen di status `DILAPORKAN`.
- Teknisi demo mulai dengan lokasi dekat alamat contoh dan dispatcher menerima lokasi yang sedikit lebih lama, sehingga tawaran berjalan di instalasi baru.
- Pesan validasi server kini ditampilkan, logout selalu menghapus sesi lokal, dan aksi batal serta kirim langsung memperbarui tampilan.
- Layar pencarian kini menangani pembatalan dan kegagalan muat, serta daftar pekerjaan teknisi menyertakan `MENUNGGU_KONFIRMASI`.

## [2.19.0] - 2026-11-26

### Diperbaiki

- **Navigasi tab**: berpindah tab dari layar mana pun sekarang selalu memicu navigasi. Opsi `popUpTo(target)` sebelumnya membuat aksi itu jadi no-op bila tab tersebut sudah ada di back stack, sehingga pengguna terpaksa menekan tombol kembali.
- **Bidang teks**: label kosong tidak lagi menyembunyikan placeholder. Petunjuk Username dan Password tampil sebelum mengetik, dengan warna placeholder yang jelas.
- **Layar Akun**: header profil lebih ringkas, baris dikelompokkan di bawah bagian Akun dan Teknisi, serta jarak memakai token desain.
- **Tombol LOGIN**: kini memenuhi lebar formulir dan memakai state loading yang sama, bukan spinner terpisah.
- **Kelancaran startup**: animasi berkelanjutan saat backend tertanam disiapkan dihapus untuk mengurangi frame drop pada perangkat lambat.

## [2.18.0] - 2026-11-26

### Diperbaiki

- **Crash saat membuka aplikasi**: Room menolak migrasi yang nomor awalnya juga terdaftar di `fallbackToDestructiveMigrationFrom`. Versi 3 kini memakai jalur eksplisit `3 -> 4 -> 5`, dan hanya cache lebih lama yang dibangun ulang.
- **Startup backend tertanam**: deteksi skema lama tidak lagi meminta metadata indeks H2 dengan nama tabel kosong. Kini indeks dicari di tabel `payments`, beserta tes regresi.
- **Ikon brand tema terang**: ikon putih sebelumnya tak terlihat di Beranda. Sekarang memakai warna primary.

## [2.17.0] - 2026-11-26

### Ditambahkan

- **Cek koneksi server dan bantuan**: Pengaturan kini punya tombol pemeriksaan `/health` dan FAQ yang bisa dibuka, mencakup pemesanan, teknisi tidak ditemukan, dan pengaturan LAN.
- **Filter notifikasi**: pusat notifikasi bisa menampilkan semua item atau hanya yang belum dibaca.
- Unggah foto pendaftaran teknisi kini publik, sehingga pendaftaran bisa selesai sebelum akun dibuat.

### Diperbaiki

- Tombol mati kini berfungsi: baris notifikasi membuka pesanan, lonceng chat membuka notifikasi, baris Tentang membuka Pengaturan, "Cari teknisi pengganti" dan "Lihat pendapatan" benar-benar berpindah halaman.
- Jadwal ulang dinonaktifkan saat pesanan gagal dimuat, dan tombol telepon disembunyikan bila nomor tidak tersedia.
- Lokasi teknisi kini memakai pembaruan lokasi segar saat online, bukan `lastLocation` yang bisa basih, sehingga tawaran benar-benar sampai.
- Foto kini dimuat dengan token dan alamat server yang dikonfigurasi lewat satu ImageLoader Coil. URL verifikasi admin dinormalisasi agar prefiks `/photos/` tidak dobel.
- Refresh token kini single-flight; beberapa 401 bersamaan memakai satu panggilan, dan galat server sementara tidak memaksa logout.
- Cache Room bisa dibangun ulang dengan aman saat naik dari versi lama.
- Layar pencarian dan status membatalkan polling serta pengumpul WebSocket lama; navigasi pencarian hanya terjadi sekali.
- Pembayaran ulang membatalkan pembayaran pending lama, hitung mundur memakai waktu kedaluwarsa asli, dan snackbar admin serta kata kunci pencarian tidak hilang setelah refresh.
- Peta hanya membangun ulang penanda saat nilainya berubah, hitung mundur tawaran lokal per kartu, dan pembacaan foto serta geocoding dipindah dari utas utama.

## [2.16.0] - 2026-11-26

### Ditambahkan

- **Pengalih tema dan Pengaturan**: pilih tampilan Sistem, Terang, atau Gelap dari layar Pengaturan baru. Layar yang sama mengatur alamat server dan menjelaskan mode lokal.
- **Analitik admin di server**: `GET /admin/analytics` menghitung semua pesanan, bukan hanya 50 terbaru, beserta tes integrasi. Ringkasan admin memakainya dan tetap punya fallback ke perhitungan lama.
- **Penyelesaian otomatis saat teknisi tidak ada**: setelah jendela pencarian berakhir, pesanan dibatalkan sistem dan pembayaran yang sudah lunas dikembalikan.

### Diperbaiki

- Bidang password kembali menerapkan penyamaran dan opsi keyboard, sehingga tombol tampil/sembunyi berfungsi.
- Navigasi bawah per peran kini benar-benar terpasang, dengan tab Chat dan layar daftar chat yang bisa dibuka.
- Teks di atas kontainer terang memakai peran warna on-container sehingga tetap terbaca di dua tema.
- Pesan snackbar di layar pencarian dan status kini ditampilkan lalu dihapus, sehingga pesan yang sama bisa muncul lagi.
- Lima layar tidak lagi mengambil data dua kali saat pertama dibuka. Chat membatalkan pengumpul dan polling lama sebelum memulai yang baru, serta hanya menggulir saat pesan terakhir berubah.
- Pengaturan ulang ID saat impor database kini dijalankan setelah commit data, dan layar impor tetap terpasang sehingga restart serta penghapusan sesi benar-benar berjalan.
- Database lama hanya mengadopsi migrasi yang memang sudah ada di dalamnya.
- Pembayaran pending kedua ditolak, sweep kedaluwarsa melewati baris yang bertabrakan, penilaian tidak lagi menghapus jumlah pekerjaan seed, dan ETA dihitung dari lokasi teknisi terakhir.
- Kesiapan backend tertanam tidak lagi memblokir UI ketika server LAN jarak jauh dikonfigurasi.

## [2.15.0] - 2026-11-26

### Diubah

- **Rombaan design system**: skema warna Material 3 terang dan gelap dari fondasi Figma, tipografi Plus Jakarta Sans, token jarak dan radius, serta ekstensi tema untuk warna success dan warning.
- Komponen reusable dengan preview terang dan gelap: tombol, bidang isian, label status, kartu layanan/teknisi/pesanan, rincian harga, bintang penilaian, linimasa, gelemper chat, item notifikasi, tampilan keadaan, kartu tawaran, snackbar, dialog, lembar bawah, chip pilihan, skeleton, sakelar ketersediaan, FAB, bilah atas, dan navigasi bawah per peran.
- Semua layar kini memakai token melalui nama UI lama, bilah navigasi per peran, serta kata "kamu" pada teks Bahasa Indonesia.
- Ikon aksi memiliki contentDescription dan perubahan status pembayaran diumumkan ke layanan aksesibilitas.

## [2.14.0] - 2026-11-26

### Ditambahkan

- **Server LAN untuk demo**: `start-lan-server.bat` menjalankan backend di laptop dengan database H2 lokal dan menampilkan IP LAN laptop. Beberapa HP pada WiFi yang sama bisa memakai server itu. Lihat `docs/DEPLOY_LAN.md`.
- H2 kini menjadi dependency runtime backend supaya server laptop bisa memakai file database lokal.

### Diubah

- Konfigurasi keamanan jaringan Android mengizinkan HTTP polos ke alamat LAN privat, yang dibutuhkan server demo di laptop.

## [2.13.0] - 2026-11-26

### Ditambahkan

- **Opsi backend online**: aplikasi bisa terhubung ke satu server Ktor bersama, sehingga pesanan dari satu HP langsung muncul di HP lain. Termasuk `Dockerfile` di root, packaging distribusi backend, dan `docs/DEPLOY_ONLINE.md`.

### Diperbaiki

- **Regresi startup**: H2 mode PostgreSQL punya tabel sistem bernama `users`. Deteksi skema kini hanya memeriksa schema `public`, sehingga instalasi baru menjalankan migrasi dengan benar. Instalasi yang tertinggal dengan penanda versi tanpa skema akan memperbaiki diri saat peluncuran berikutnya. Logika deteksi ada di helper JVM beserta tes regresi.
- **Alamat WebSocket**: klien WebSocket kini memakai alamat server yang diisi di layar Login, termasuk `wss` untuk HTTPS, dan menyambung ulang saat alamat berubah.

## [2.12.0] - 2026-11-26

### Ditambahkan

- **Direktori teknisi**: konsumen dapat menjelajahi teknisi terverifikasi, mencari berdasarkan nama atau keahlian, memfilter keahlian, melihat rating dan jumlah pekerjaan, serta menyimpan atau menghapus favorit. Endpoint baru `GET /consumer/technicians` beserta tes integrasi.
- **editor alamat**: layar Akun kini dapat menambah dan mengubah alamat tersimpan, termasuk tombol **Gunakan lokasi saya** dengan geocoding dan isian koordinat manual.
- **Notifikasi tersimpan**: pusat notifikasi kini bertahan setelah aplikasi dimulai ulang. Migrasi Room menambahkan tabel `cached_notifications` tanpa menghapus favorit atau pesanan tersimpan.

### Diperbaiki

- **Transfer database**: ekspor dan impor kini menyertakan `refresh_tokens`, menolak nama foto dan kolom tidak aman, membatasi ukuran arsip, membersihkan foto lama, dan menjaga konsistensi skema.
- **Backend tertanam**: migrasi dilacak dalam tabel versi, dijalankan dengan penanda versi, pernyataan idempoten, dan pemisah SQL yang memahami komentar; instalasi lama diadopsi tanpa menjalankan ulang migrasi lama. Kegagalan startup kini menampilkan layar coba lagi.
- **Kebenaran backend**: kode pesanan maju saat bentrok, tawaran ganda dan notifikasi teknisi kosong berulang dicegah, penarikan mengunci baris teknisi, rotasi refresh token mengunci baris token, lokasi basih dihapus saat teknisi offline, dan pembatas laju membuang bucket lama.
- **Perbaikan klien**: refresh senyap memakai alamat server yang dikonfigurasi, pembayaran ulang berpindah layar setelah berhasil, notifikasi penarikan tidak tertimpa, beranda teknisi menampilkan pendapatan hari ini, dan slot tidak diambil dua kali.
- **Penanganan crash**: pengecualian tidak tertangani dicatat dan diteruskan ke penangan sistem, bukan diabaikan diam-diam.

## [2.11.0] - 2026-11-26

### Ditambahkan

- **Pesan lagi**: layar struk kini punya tombol **Pesan lagi layanan ini** yang membuka form Pemesanan dengan layanan yang sama sudah dipilih. Berlaku untuk struk dari alur penilaian maupun riwayat pesanan selesai.

## [2.10.0] - 2026-11-26

### Ditambahkan

- **Teknisi favorit**: dari struk pesanan selesai, konsumen bisa menekan **Simpan teknisi favorit**. Daftar favorit tersedia di tab Akun dan bisa dihapus satu per satu. Data disimpan lokal di Room, tidak memerlukan endpoint baru.
- Basis data cache naik ke versi 3 dengan tabel `favorite_technicians`.

## [2.9.0] - 2026-11-26

### Ditambahkan

- **Buat layanan baru**: panel admin kini bisa menambah layanan (nama, harga mulai, biaya kunjungan) lewat tombol **Layanan baru**, selain mengubah layanan yang ada. Endpoint `POST /admin/services` dan tes integrasi terkait.
- **Kamera untuk lapor masalah**: layar Lapor masalah kini juga punya tombol **Ambil foto**, melengkapi K-14 seperti form Pemesanan dan Selesaikan pekerjaan.

## [2.8.0] - 2026-11-25

### Ditambahkan

- **Analitik panel admin**: ringkasan kini menampilkan grafik batang pesanan 7 hari terakhir dan tiga status pesanan terbanyak. Data dihitung dari daftar pesanan admin yang sudah ada, tanpa endpoint baru atau dependensi grafik.

## [2.7.0] - 2026-11-25

### Diubah

- **Beranda offline-first (kriteria non-fungsional PRD)**: layanan dan alamat kini disimpan di cache Room bersama pesanan. Beranda langsung menampilkan data tersimpan saat dibuka, lalu menyegarkannya dari backend. Jika backend tidak bisa dijangka, data terakhir tetap tampil.
- Basis data cache dinaikkan ke versi 2 dengan tabel `cached_services` dan `cached_addresses`. Karena memakai `fallbackToDestructiveMigration`, hanya cache yang dikosongkan saat pembaruan; data backend tertanam tidak terpengaruh.

## [2.6.0] - 2026-11-25

### Ditambahkan

- **Pencarian pesanan**: tab Pesanan kini punya kolom cari berdasarkan kode pesanan atau nama layanan. Filter bekerja pada tab Aktif dan Riwayat.

### Diubah

- **Aksesibilitas**: `TKTextButton` kini punya tinggi sentuh minimal 48 dp sesuai kriteria non-fungsional PRD.

## [2.5.0] - 2026-11-25

### Ditambahkan

- **Ambil foto dengan kamera (K-05, T-08)**: form Pemesanan dan layar Selesaikan pekerjaan kini punya tombol **Ambil foto** memakai kamera perangkat melalui `ACTION_IMAGE_CAPTURE` dan `FileProvider`. Foto langsung diunggah ke backend seperti foto dari galeri, tanpa izin kamera tambahan.

## [2.4.0] - 2026-11-25

### Ditambahkan

- **Tarik saldo teknisi (T-11)**: tombol **Tarik saldo** kini membuat catatan penarikan sungguhan di backend, bukan hanya notifikasi lokal. Saldo berkurang dan riwayat penarikan tampil di layar Pendapatan. Minimal penarikan Rp1 dan tidak boleh melebihi saldo.
- Migrasi `V4__withdrawals.sql` menambah tabel `withdrawals`, termasuk indeks teknisi dan waktu. Tabel ini juga ikut diekspor dan diimpor bersama data lain.

## [2.3.0] - 2026-11-25

### Ditambahkan

- **Pusat notifikasi**: perubahan status pesanan, tawaran kerja, tawaran kedaluarsa, dan pesan masuk kini tercatat sebagai notifikasi dalam aplikasi. Buka lewat menu **Notifikasi** di Akun konsumen, Akun teknisi, atau panel admin. Tersedia **Tandai dibaca** dan **Hapus semua**.
- Ini memenuhi fallback PRD K-18 dan T-14: tanpa FCM, WebSocket tetap menghasilkan notifikasi yang bisa dilihat pengguna.

## [2.2.0] - 2026-11-24

### Diubah

- **Desain dan animasi**: tombol utama dan kartu kini memberi umpan balik tekan memakai spring tactile. Layar masuk, Beranda, Pesanan, dan panel admin memiliki entrance halus (fade dan geser 18 px, 300 ms). Logo pada layar "Menyiapkan aplikasi..." bernapas lembut.
- Semua animasi memakai primitive Compose bawaan, tanpa dependensi baru, dan otomatis mati ketika pengguna mengaktifkan pengaturan "hapus animasi" di Android.
- Animasi hanya mengubah `alpha` dan transform, sehingga tidak memicu ulang layout dan tetap ringan.

## [2.1.0] - 2026-11-24

### Ditambahkan

- **Struk PDF (K-20)**: tombol **Bagikan struk PDF** pada layar struk membuat PDF memakai `PdfDocument` bawaan Android dan membagikannya lewat `FileProvider`. Tidak ada dependensi baru.
- **Pelacakan lokasi berkala (T-03, T-07)**: teknisi mengirim lokasi tiap 15 detik saat online dan tiap 5 detik saat status `DALAM_PERJALANAN`, memenuhi alur pelacakan langsung di PRD.

## [2.0.3] - 2026-11-24

### Diubah

- **Native**: Android 12+ kini memakai splash screen sistem dengan tanda merek di atas Biru malam. Tidak ada dependensi tambahan.
- **Lancar**: H2 disetel dengan cache 8 MB dan write delay 500 ms agar operasi lokal lebih ringan. Waktu inisialisasi backend dicatat di logcat pada build debug untuk pemantauan.
- File `themes.xml` dipisah per versi Android agar atribut splash hanya dipakai di API 31+.

## [2.0.2] - 2026-11-24

### Perbaikan bug

- **Kompatibilitas instalasi**: APK kini ditandatangani dengan skema v1, v2, dan v3 sekaligus. Beberapa installer OEM menolak APK yang hanya bertanda tangan v2 dengan pesan "paket tampaknya tidak valid".
- Jika aplikasi versi lama masih terpasang, terutama APK debug, hapus dulu aplikasi tersebut sebelum memasang rilis ini karena tanda tangan debug berbeda dengan rilis.

### Diubah

- **Native**: mengaktifkan callback tombol kembali prediktif di Android 13+.
- Log error backend hanya ditulis di logcat pada build debug, sehingga rilis lebih bersih.

## [2.0.1] - 2026-11-23

### Diubah

- **Performa dan ukuran**: rilis kini memakai R8 dan resource shrinking. APK turun dari sekitar 23 MB menjadi 7,6 MB.
- **Ringan**: permission yang tidak dipakai dihapus (kamera, notifikasi, foreground service, lokasi latar belakang). Jejak H2 dinonaktifkan agar tidak membuat file trace di perangkat.
- **Lancar**: alamat server di-cache dalam memori, jadi tidak ada pembacaan DataStore pada setiap permintaan API. Layar "Menyiapkan aplikasi..." kini menampilkan logo merek.
- **Stabil**: parser timestamp Android menerima format H2 dengan pemisah spasi dan offset tanpa titik dua. Penanganan 401 stale tidak lagi membuat aplikasi crash. Aturan R8 ditambahkan agar JWT dan bcrypt tetap bekerja setelah minifikasi.

## [2.0.0] - 2026-11-23

### Ditambahkan

- **Backend tertanam**: Ktor, Exposed, dan H2 mode PostgreSQL kini berjalan di dalam proses aplikasi. Tidak perlu Docker, PostgreSQL, atau server terpisah untuk memakai aplikasi.
- **Ekspor dan impor database**: panel admin memiliki menu **Ekspor database** dan **Impor database**. Arsip zip berisi semua baris tabel dalam `database.json` dan foto terkait. Impor menimpa seluruh data setelah validasi dan bisa digulung balik jika gagal, lalu sesi dihapus agar pengguna masuk ulang.

### Diubah

- Default alamat API menjadi `http://127.0.0.1:8080`. Network security config mengizinkan cleartext hanya untuk localhost, emulator, dan `.lan`.
- Inisialisasi backend berjalan di background dengan layar "Menyiapkan aplikasi..." agar tidak memicu ANR.
- Column type timestamp khusus di Android memakai `getString`, karena `ResultSet.getObject(index, Class)` tidak tersedia di `java.sql` Android.
- Modul `backend` tetap bisa dijalankan sebagai server JVM untuk pengembangan dan tes.

## [1.3.0] - 2026-11-21

### Ditambahkan

- **Alamat server**: tautan **Atur alamat server** di layar masuk memungkinkan satu APK dipakai di emulator maupun ponsel fisik. Alamat disimpan di perangkat dan dipakai setiap permintaan lewat interceptor OkHttp. Kosongkan kolom untuk kembali ke `http://10.0.2.2:8080`.

### Perbaikan bug

- **Pesan error**: teks teknis mentah (misalnya "failed to connect to /10.0.2.2 ... after 15000ms") tidak lagi tampil di UI. Semua layar kini memakai pesan Bahasa Indonesia yang pendek dan jelas.
- **Layar masuk**: kolom username dan password tidak lagi berbingkai merah saat gagal karena masalah jaringan. Bingkai merah hanya muncul untuk username/password salah atau akun terkunci.
- **Jaringan**: cleartext diizinkan untuk alamat backend lokal yang dikonfigurasi, sesuai kebutuhan demo.

## [1.2.6] - 2026-11-21

### Peningkatan

- **Performa**: Beranda konsumen kini memuat layanan, alamat, dan pesanan secara paralel; Pemesanan memuat layanan dan alamat secara paralel; beranda teknisi memuat profil, pesanan, penghasilan, dan tawaran secara paralel. Waktu muat dashboard kini ditentukan oleh permintaan terlama, bukan jumlah permintaan.

## [1.2.5] - 2026-11-20

### Diubah

- **Desain layar 02 (Beranda)**: baris lokasi kini menampilkan label alamat diikuti alamat lengkap, misalnya "Rumah · Jl. Tebet Barat Dalam...", sesuai draf.
- **Tes integrasi**: dua tes baru mengunci alur gagal bayar lalu bayar ulang dengan metode lain, serta CRUD alamat dan jadwal ulang saat teknisi belum ditentukan. Total tes backend menjadi 20.

## [1.2.4] - 2026-11-20

### Diubah

- **Backend**: migrasi `V3__dispatch_indexes.sql` menambah indeks komposit untuk query perawatan (`payments(status, expires_at)`, `orders(status, updated_at)`), penawaran kerja (`job_offers(order_id, status, expires_at)`), dan pencarian teknisi terverifikasi online. Migrasi terverifikasi di PostgreSQL dan H2.
- **Desain layar 10 (Pembayaran gagal)**: ikon kartu merah dalam kotak merah muda sesuai draf.
- **Audit alur**: lapor masalah sampai kunjungan ulang (tawaran kembali ke teknisi yang sama) dan pembatalan pesanan kini terverifikasi dengan 8 pengecekan end-to-end.

## [1.2.3] - 2026-11-20

### Diubah

- **Desain layar 08 (Penilaian)**: label jumlah bintang kini Oranye kilat, tag cepat memakai bingkai oranye dengan teks oranye, dan kartu struk memakai hijau pucat dengan centang di dalam kartu, sesuai draf.
- **Desain layar 12 (Lapor masalah)**: alasan yang dipilih kini berbingkai oranye; unggah foto kini berupa kotak putus-putus selebar layar dengan keterangan "Maksimal 3 foto · JPG atau PNG", sesuai draf.
- **Dokumentasi**: `docs/DESIGN_AUDIT.md` memakai Biru malam `#1B274D` dan mencatat penyesuaian 08, 12, dan chip slot waktu.

## [1.2.2] - 2026-11-20

### Diubah

- **Backend**: perawatan otomatis (kedaluwarsa pembayaran dan konfirmasi otomatis setelah 24 jam) sekarang berjalan di dalam transaksi database. Sebelumnya kedua fungsi melempar `IllegalStateException: No transaction in context` pada setiap tick, sehingga pembayaran kedaluwarsa dan konfirmasi lama tidak pernah diproses. Log backend bersih.
- **Aplikasi**: layar Beranda, Pesanan, beranda dan daftar pekerjaan tukang, serta ringkasan admin kini memuat ulang data saat aplikasi kembali ke latar depan. Status terbaru langsung tampil tanpa menutup aplikasi.
- **Pemesanan**: chip slot waktu yang tersedia kini memakai teks Biru malam di atas kartu putih dengan garis tepi sesuai rancangan. Sebelumnya teks putih di atas kartu putih membuat jam tidak terbaca.
- **Tes**: tes integrasi baru untuk kedua fungsi perawatan otomatis. `.gitignore` mengabaikan folder `backend/uploads/` yang dibuat saat unggah foto.

## [1.2.1] - 2026-11-19

### Diubah

- Ikon launcher, adaptive icon (foreground dan monokrom), serta tanda merek dalam aplikasi dirender ulang dari master beresolusi tinggi dengan tepi yang lebih tajam.
- Layar pembayaran: kartu metode pembayaran terpilih kini berbingkai Oranye kilat dengan ikon oranye sesuai rancangan.
- README: logo merek ditambahkan di header; tangkapan layar (Beranda, Pesanan, Akun) diperbarui dengan tampilan baru; folder `assets/` ditambahkan ke struktur proyek.

## [1.2.0] - 2026-11-19

### Ditambahkan

- **Identitas visual**: ikon aplikasi kini memakai tanda persis dari Identitas Visual (Atap Kilat): ikon launcher kotak, lingkaran, adaptive icon dengan lapisan monokrom untuk ikon tematik Android 13+.
- **Bahasa default**: dokumentasi dan metadata proyek memakai Bahasa Indonesia (`README.md`, `CHANGELOG.md` sebagai dokumen utama; versi Inggris tersedia di `README.en.md` dan `CHANGELOG.en.md`); deskripsi repositori memakai Bahasa Indonesia.

### Diubah

- **UI**: layar Masuk (Bolt + wordmark dua warna "Tukang"/"Kilat", ikon VerifiedUser + tagline sesuai Rancangan), Beranda (wordmark dua warna, kartu layanan tanpa chevron).
- **Palet**: Biru malam `#1B274D`, Biru kabut `#B9CAD6` per Identitas Visual (nilai sebelumnya tidak persis sama).

## [1.1.0] - 2026-11-19

### Ditambahkan

- **Tukang**: bagian "Ulasan saya" di layar akun menampilkan ulasan (bintang, tag, komentar, tanggal) dari konsumen.
- **Tukang**: bagian "Jadwal berikutnya" di layar beranda menampilkan pekerjaan terjadwal yang akan datang.
- **Tukang**: endpoint ulasan `GET /technician/reviews` dengan tes integrasi.
- **Admin**: pengelolaan kode promo (`GET/PUT /admin/promo-codes`) dengan daftar, buat, aktifkan dan nonaktifkan; diskon tampil langsung di alur pembayaran konsumen.
- **Konsumen**: tombol "Bagikan struk" di layar struk.
- Tes backend: siklus promo (buat, nonaktifkan, tolak di pembayaran), RBAC rute promo admin, ulasan teknisi setelah penilaian.

## [1.0.0] - 2026-11-19

### Ditambahkan

- **Aplikasi konsumen**: 12 layar (masuk, beranda, pemesanan, pembayaran, pencarian teknisi, status pesanan, pekerjaan selesai, konfirmasi, penilaian, lapor masalah, tab pesanan, akun) terhubung ke backend sungguhan.
- **Aplikasi tukang**: beranda dengan sakelar online/offline, tawaran pekerjaan real-time dengan hitung mundur 60 detik, aksi pekerjaan berurutan (berangkat, tiba, mulai bekerja, selesaikan dengan foto bukti), pendapatan dengan komisi platform 15%, pengelolaan akun.
- **Panel admin**: ringkasan, verifikasi tukang (KTP dan selfie), laporan masalah dengan penjadwalan kunjungan ulang, filter pesanan, simulasi pembayaran, pengelolaan layanan.
- **Backend**: Ktor dengan autentikasi JWT (access token 15 menit, refresh token 14 hari dengan rotasi), RBAC di setiap rute, hash password bcrypt dengan penguncian setelah 5 percobaan gagal (5 menit), state machine pesanan dengan validasi aktor, dispatcher tukang terdekat yang online dengan keahlian sesuai dalam radius, kode promo, event WebSocket dengan fallback polling, dan migrasi Flyway.
- **Data demo**: layanan (Perbaikan Listrik, Pipa Bocor, Servis AC), slot (09.00, 10.00-11.00, 13.00), promo `HEMAT25`, akun demo untuk admin, konsumen, dan dua teknisi.
- **Verifikasi**: tes integrasi backend mencakup autentikasi, RBAC, siklus pesanan lengkap, simulator pembayaran, aturan pembatalan, dan isolasi akses; tes unit state machine; build debug Android di CI; scan rahasia gitleaks.

[8.24.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.24.0
[8.23.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.23.0
[8.22.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.22.0
[8.21.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.21.0
[8.20.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.20.0
[8.19.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.19.0
[8.18.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.18.0
[8.17.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.17.0
[8.16.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.16.0
[8.15.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.15.0
[8.14.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.14.0
[8.13.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.13.0
[8.12.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.12.0
[8.11.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.11.0
[8.10.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.10.0
[8.9.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.9.0
[8.8.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.8.0
[8.7.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.7.0
[8.6.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.6.0
[8.5.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.5.0
[8.4.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.4.0
[8.3.10]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.10
[8.3.9]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.9
[8.3.8]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.8
[8.3.7]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.7
[8.3.6]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.6
[8.3.5]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.5
[8.3.4]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.4
[8.3.3]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.3
[8.3.2]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.2
[8.3.1]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.1
[8.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.0
[8.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.2.0
[8.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.1.0
[8.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.0.0
[7.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v7.3.0
[7.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v7.2.0
[7.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v7.1.0
[7.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v7.0.0
[6.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v6.3.0
[6.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v6.2.0
[6.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v6.1.0
[6.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v6.0.0
[5.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v5.3.0
[5.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v5.2.0
[5.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v5.1.0
[5.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v5.0.0
[4.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v4.3.0
[4.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v4.2.0
[4.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v4.1.0
[4.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v4.0.0
[3.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v3.1.0
[3.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v3.0.0
[2.21.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.21.0
[2.20.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.20.0
[2.19.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.19.0
[2.18.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.18.0
[2.17.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.17.0
[2.16.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.16.0
[2.15.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.15.0
[2.14.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.14.0
[2.13.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.13.0
[2.12.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.12.0
[2.11.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.11.0
[2.10.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.10.0
[2.9.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.9.0
[2.8.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.8.0
[2.7.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.7.0
[2.6.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.6.0
[2.5.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.5.0
[2.4.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.4.0
[2.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.3.0
[2.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.2.0
[2.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.1.0
[2.0.3]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.0.3
[2.0.2]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.0.2
[2.0.1]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.0.1
[2.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.0.0
[1.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.3.0
[1.2.6]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.6
[1.2.5]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.5
[1.2.4]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.4
[1.2.3]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.3
[1.2.2]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.2
[1.2.1]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.1
[1.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.0
[1.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.1.0
[1.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.0.0
