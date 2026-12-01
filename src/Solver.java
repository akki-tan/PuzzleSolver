// Pemilik: Kak Qim

/**
 * Koordinator utama pencarian susunan puzzle berbasis Best-Buddy dan
 * Simulated Annealing paralel. Mengoordinasikan evaluasi papan, tabel kandidat,
 * konstruksi awal, pendinginan SA, serta pemolesan akhir.
 */
public class Solver {
    private final PenilaiPapan penilai;
    private final TabelKandidat tabelKandidat;
    private final PenyusunBestBuddy penyusunBestBuddy;
    private final PemolesPapan pemolesPapan;

    private volatile ThreadMonitor monitor;
    private volatile LiveViewer viewer;

    // Siapkan komponen penilai, tabel kandidat, penyusun awal, dan pemoles papan
    public Solver(CompatibilityTable tabel, int baris, int kolom) {
        this.penilai = new PenilaiPapan(tabel, baris, kolom);
        this.tabelKandidat = new TabelKandidat(penilai);
        this.penyusunBestBuddy = new PenyusunBestBuddy(penilai, tabelKandidat);
        this.pemolesPapan = new PemolesPapan(penilai, tabelKandidat, penyusunBestBuddy);
    }

    // Pasang pemantau statistik thread dan jendela preview LiveViewer
    public void pasangPemantau(ThreadMonitor monitor, LiveViewer viewer) {
        this.monitor = monitor;
        this.viewer = viewer;
    }

    /** Menjalankan pipeline penyusunan puzzle untuk satu worker thread. */
    public int[] anneal(int[] papanAwal, long seed, boolean pakaiBerbagi, int jedaSync, int idThread) {
        java.util.Random rand = new java.util.Random(seed + idThread);
        int n = papanAwal.length;
        if (n < 2) {
            return papanAwal.clone();
        }

        ThreadMonitor mon = this.monitor;
        LiveViewer view = this.viewer;

        if (view != null) {
            view.update(idThread, papanAwal, penilai.hitungSkor(papanAwal), "papan acak (awal)");
        }

        // Thread 0 berjalan deterministik tanpa noise agar selalu punya kandidat acuan yang bersih.
        double noise = (idThread == 0) ? 0.0 : 0.02;
        int[] papan = penyusunBestBuddy.bangunDariJangkarTerbaik(papanAwal, 4, rand, noise, idThread, view);

        int[] papanTerbaik = jalankanSimulatedAnnealing(papan, rand, pakaiBerbagi, jedaSync, idThread, mon, view);
        papanTerbaik = pemolesPapan.poles(papanTerbaik);

        if (pakaiBerbagi) {
            SharedBest.sync(penilai.hitungSkor(papanTerbaik), papanTerbaik);
        }
        if (view != null) {
            view.update(idThread, papanTerbaik, penilai.hitungSkor(papanTerbaik), "selesai");
        }
        return papanTerbaik;
    }

    // Jalankan optimasi Simulated Annealing dengan kalibrasi suhu otomatis dan SharedBest
    private int[] jalankanSimulatedAnnealing(int[] papan, java.util.Random rand, boolean pakaiBerbagi,
                                             int jedaSync, int idThread, ThreadMonitor mon, LiveViewer view) {
        int n = papan.length;
        int skor = penilai.hitungSkor(papan);
        int skorTerbaik = skor;
        int[] papanTerbaik = papan.clone();
        int[] posisiTile = buatIndeksPosisi(papan);

        double rataSelisih = kalibrasiRataSelisih(papan, rand, 200);
        int jumlahLangkah = Math.max(20000, n * 800);
        double suhu = Math.max(1.0, rataSelisih * 0.03);
        double suhuAkhir = Math.max(0.5, rataSelisih * 0.0005);
        double faktorTurun = Math.pow(suhuAkhir / suhu, 1.0 / jumlahLangkah);
        int jedaPantau = (jedaSync > 0) ? jedaSync : Math.max(100, jumlahLangkah / 50);
        int kMax = tabelKandidat.getKMax();

        for (int langkah = 0; langkah < jumlahLangkah; langkah++) {
            int posisiA = rand.nextInt(n);
            int posisiB = -1;

            if (kMax > 0 && rand.nextDouble() < 0.7) {
                posisiB = tabelKandidat.pilihKandidatTetangga(papan, posisiTile, posisiA, rand);
            }
            if (posisiB < 0 || posisiB == posisiA) {
                posisiB = rand.nextInt(n - 1);
                if (posisiB >= posisiA) posisiB++;
            }

            int selisih = penilai.hitungSelisihTukar(papan, posisiA, posisiB);
            boolean terima = (selisih <= 0) || (rand.nextDouble() < Math.exp(-selisih / suhu));

            if (terima) {
                penilai.tukar(papan, posisiA, posisiB);
                posisiTile[papan[posisiA]] = posisiA;
                posisiTile[papan[posisiB]] = posisiB;
                skor += selisih;
                if (skor < skorTerbaik) {
                    skorTerbaik = skor;
                    papanTerbaik = papan.clone();
                }
            }

            if (pakaiBerbagi && jedaSync > 0 && (langkah + 1) % jedaSync == 0) {
                int[] dariBersama = SharedBest.sync(skorTerbaik, papanTerbaik);
                // Thread 0 tidak di-override agar eksplorasi terbaik awalnya tetap terjaga.
                if (idThread != 0 && dariBersama != null && langkah >= jumlahLangkah / 2) {
                    int skorBersama = penilai.hitungSkor(dariBersama);
                    if (skorBersama < skor) {
                        papan = dariBersama.clone();
                        skor = skorBersama;
                        perbaruiIndeksPosisi(papan, posisiTile);
                        if (skor < skorTerbaik) {
                            skorTerbaik = skor;
                            papanTerbaik = papan.clone();
                        }
                    }
                }
            }

            if ((langkah + 1) % jedaPantau == 0) {
                if (mon != null) {
                    mon.catat(idThread, langkah + 1, skor);
                }
                if (view != null) {
                    view.update(idThread, papan, skor);
                }
            }

            suhu *= faktorTurun;
        }
        return papanTerbaik;
    }

    // Hitung rata-rata perubahan skor dari tukar acak untuk menentukan skala suhu
    private double kalibrasiRataSelisih(int[] papan, java.util.Random rand, int jumlahUji) {
        int n = papan.length;
        double jumlahSampel = 0;
        for (int i = 0; i < jumlahUji; i++) {
            int a = rand.nextInt(n);
            int b = rand.nextInt(n - 1);
            if (b >= a) b++;
            jumlahSampel += Math.abs(penilai.hitungSelisihTukar(papan, a, b));
        }
        return Math.max(1.0, jumlahSampel / jumlahUji);
    }

    // Buat array lookup posisi saat ini dari setiap ID tile
    private int[] buatIndeksPosisi(int[] papan) {
        int[] posisiTile = new int[papan.length];
        perbaruiIndeksPosisi(papan, posisiTile);
        return posisiTile;
    }

    // Sinkronkan array lookup posisiTile dengan isi papan terbaru
    private void perbaruiIndeksPosisi(int[] papan, int[] posisiTile) {
        for (int i = 0; i < papan.length; i++) {
            posisiTile[papan[i]] = i;
        }
    }

    // Hitung total biaya ketidakcocokan tepi seluruh papan
    public int hitungSkor(int[] papan) {
        return penilai.hitungSkor(papan);
    }

    // Tukar posisi dua tile pada papan
    public void tukar(int[] papan, int posisiA, int posisiB) {
        penilai.tukar(papan, posisiA, posisiB);
    }
}
