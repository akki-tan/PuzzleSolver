// Pemilik: Kak Qim

/**
 * Melakukan prekomputasi daftar top-K kandidat tetangga per arah, nilai terbaik
 * kedua untuk normalisasi Paikin-Tal, serta skor keunikan tiap tile untuk
 * memilih jangkar dan kandidat tukar terarah pada Simulated Annealing.
 */
public class TabelKandidat {
    private final PenilaiPapan penilai;
    private int kMax;
    private int[][] topKanan;
    private int[][] topKiri;
    private int[][] topBawah;
    private int[][] topAtas;
    private int[] secondKanan;
    private int[] secondKiri;
    private int[] secondBawah;
    private int[] secondAtas;
    private double[] keunikanTile;
    private double batasUnik;

    // Bangun indeks top-K kandidat tetangga dan skor keunikan semua tile
    public TabelKandidat(PenilaiPapan penilai) {
        this.penilai = penilai;
        bangunTopKandidat();
    }

    // Isi daftar top-8 kandidat per arah untuk seluruh tile lalu tentukan batas unik
    private void bangunTopKandidat() {
        int[][] kanan = penilai.getKanan();
        int[][] bawah = penilai.getBawah();
        int n = kanan.length;
        kMax = Math.min(8, Math.max(0, n - 1));
        if (kMax == 0) {
            return;
        }

        topKanan = new int[n][kMax];
        topKiri = new int[n][kMax];
        topBawah = new int[n][kMax];
        topAtas = new int[n][kMax];
        secondKanan = new int[n];
        secondKiri = new int[n];
        secondBawah = new int[n];
        secondAtas = new int[n];
        keunikanTile = new double[n];

        double[] semuaUnik = new double[n];
        for (int t = 0; t < n; t++) {
            double r1 = isiTop(t, kanan, true, topKanan[t], secondKanan);
            double r2 = isiTop(t, kanan, false, topKiri[t], secondKiri);
            double r3 = isiTop(t, bawah, true, topBawah[t], secondBawah);
            double r4 = isiTop(t, bawah, false, topAtas[t], secondAtas);
            double terbaik = Math.min(Math.min(r1, r2), Math.min(r3, r4));
            keunikanTile[t] = terbaik;
            semuaUnik[t] = terbaik;
        }
        java.util.Arrays.sort(semuaUnik);
        // Ambil kuartil terbawah (25% rasio terkecil) sebagai ambang tile paling bertekstur unik.
        batasUnik = semuaUnik[Math.max(0, n / 4 - 1)];
    }

    // Cari top-8 tile terbaik di satu arah lalu kembalikan rasio keunikannya
    private double isiTop(int t, int[][] tabel, boolean barisTetap, int[] tujuan, int[] secondOut) {
        int n = tabel.length;
        int[] bestSkor = new int[kMax];
        int[] bestId = new int[kMax];
        for (int i = 0; i < kMax; i++) {
            bestSkor[i] = Integer.MAX_VALUE;
            bestId[i] = -1;
        }

        for (int u = 0; u < n; u++) {
            if (u == t) continue;
            int s = barisTetap ? tabel[t][u] : tabel[u][t];
            if (s < bestSkor[kMax - 1]) {
                int pos = kMax - 1;
                while (pos > 0 && s < bestSkor[pos - 1]) {
                    bestSkor[pos] = bestSkor[pos - 1];
                    bestId[pos] = bestId[pos - 1];
                    pos--;
                }
                bestSkor[pos] = s;
                bestId[pos] = u;
            }
        }
        System.arraycopy(bestId, 0, tujuan, 0, kMax);
        secondOut[t] = (kMax >= 2) ? bestSkor[1] : bestSkor[0];
        if (kMax >= 2) {
            // Smoothing +40 mencegah rasio ekstrem pada tepi bergradien halus atau skor mendekati 0.
            return (bestSkor[0] + 40.0) / (bestSkor[1] + 40.0);
        }
        return 1.0;
    }

    /** Memilih hingga {@code jumlah} tile jangkar yang memenuhi ambang keunikan. */
    public int[] pilihDaftarJangkar(int[] papanAwal, int jumlah) {
        if (keunikanTile == null) {
            return new int[]{papanAwal[0]};
        }
        int[] daftar = new int[Math.min(jumlah, papanAwal.length)];
        int idx = 0;
        for (int t : papanAwal) {
            if (keunikanTile[t] <= batasUnik) {
                daftar[idx++] = t;
                if (idx == daftar.length) break;
            }
        }
        if (idx == 0) {
            return new int[]{papanAwal[0]};
        }
        return java.util.Arrays.copyOf(daftar, idx);
    }

    /** Memilih posisi tile kandidat yang cocok untuk bertetangga dengan sel di posisiA. */
    public int pilihKandidatTetangga(int[] papan, int[] posisiTile, int posisiA, java.util.Random rand) {
        int baris = penilai.getBaris();
        int kolom = penilai.getKolom();
        int rA = posisiA / kolom;
        int cA = posisiA % kolom;
        int[] dir = new int[4];
        int cnt = 0;
        if (cA > 0) dir[cnt++] = 0;
        if (cA < kolom - 1) dir[cnt++] = 1;
        if (rA > 0) dir[cnt++] = 2;
        if (rA < baris - 1) dir[cnt++] = 3;
        if (cnt == 0) return -1;

        int d = dir[rand.nextInt(cnt)];
        int k = (rand.nextDouble() < 0.6) ? 0 : rand.nextInt(kMax);
        int kandidatTile;
        if (d == 0) kandidatTile = topKanan[papan[posisiA - 1]][k];
        else if (d == 1) kandidatTile = topKiri[papan[posisiA + 1]][k];
        else if (d == 2) kandidatTile = topBawah[papan[posisiA - kolom]][k];
        else kandidatTile = topAtas[papan[posisiA + kolom]][k];

        return posisiTile[kandidatTile];
    }

    // Ambil jumlah maksimal kandidat terbaik yang disimpan (maks 8)
    public int getKMax() {
        return kMax;
    }

    // Ambil daftar top kandidat untuk tetangga sebelah kanan
    public int[][] getTopKanan() {
        return topKanan;
    }

    // Ambil daftar top kandidat untuk tetangga sebelah kiri
    public int[][] getTopKiri() {
        return topKiri;
    }

    // Ambil daftar top kandidat untuk tetangga sebelah bawah
    public int[][] getTopBawah() {
        return topBawah;
    }

    // Ambil daftar top kandidat untuk tetangga sebelah atas
    public int[][] getTopAtas() {
        return topAtas;
    }

    // Ambil skor terbaik kedua arah kanan tiap tile (untuk normalisasi)
    public int[] getSecondKanan() {
        return secondKanan;
    }

    // Ambil skor terbaik kedua arah kiri tiap tile (untuk normalisasi)
    public int[] getSecondKiri() {
        return secondKiri;
    }

    // Ambil skor terbaik kedua arah bawah tiap tile (untuk normalisasi)
    public int[] getSecondBawah() {
        return secondBawah;
    }

    // Ambil skor terbaik kedua arah atas tiap tile (untuk normalisasi)
    public int[] getSecondAtas() {
        return secondAtas;
    }
}
