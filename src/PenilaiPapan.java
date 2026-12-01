// Pemilik: Kak Qim

/**
 * Menghitung skor ketidakcocokan tepi papan, selisih biaya saat dua tile
 * ditukar, serta utilitas penukaran posisi pada papan 1D.
 */
public class PenilaiPapan {
    private final int[][] kanan;
    private final int[][] bawah;
    private final int baris;
    private final int kolom;

    // Simpan referensi tabel kecocokan tepi dan ukuran grid papan
    public PenilaiPapan(CompatibilityTable tabel, int baris, int kolom) {
        this.kanan = tabel.getKanan();
        this.bawah = tabel.getBawah();
        this.baris = baris;
        this.kolom = kolom;
    }

    // Ambil matriks skor tepi kanan-kiri antar tile
    public int[][] getKanan() {
        return kanan;
    }

    // Ambil matriks skor tepi bawah-atas antar tile
    public int[][] getBawah() {
        return bawah;
    }

    // Ambil jumlah baris grid puzzle
    public int getBaris() {
        return baris;
    }

    // Ambil jumlah kolom grid puzzle
    public int getKolom() {
        return kolom;
    }

    /** Menghitung total biaya ketidakcocokan tepi seluruh papan. */
    public int hitungSkor(int[] papan) {
        int total = 0;
        for (int i = 0; i < papan.length; i++) {
            int row = i / kolom;
            int col = i % kolom;
            int id = papan[i];
            if (col < kolom - 1) {
                total += kanan[id][papan[i + 1]];
            }
            if (row < baris - 1) {
                total += bawah[id][papan[i + kolom]];
            }
        }
        return total;
    }

    /** Menghitung perubahan skor (O(1)) apabila tile di posisiA dan posisiB ditukar. */
    public int hitungSelisihTukar(int[] papan, int posisiA, int posisiB) {
        int sebelum = skorTetangga(papan, posisiA, posisiB);
        tukar(papan, posisiA, posisiB);
        int sesudah = skorTetangga(papan, posisiA, posisiB);
        tukar(papan, posisiA, posisiB);
        return sesudah - sebelum;
    }

    // Hitung jumlah biaya tepi yang terhubung ke posisiA dan posisiB
    private int skorTetangga(int[] papan, int posisiA, int posisiB) {
        int total = 0;

        int barisA = posisiA / kolom;
        int kolomA = posisiA % kolom;
        int tileA = papan[posisiA];
        if (kolomA > 0) total += kanan[papan[posisiA - 1]][tileA];
        if (kolomA < kolom - 1) total += kanan[tileA][papan[posisiA + 1]];
        if (barisA > 0) total += bawah[papan[posisiA - kolom]][tileA];
        if (barisA < baris - 1) total += bawah[tileA][papan[posisiA + kolom]];

        // Lewati sisi bersama A-B pada perhitungan B agar tepi yang bersebelahan tidak dihitung ganda.
        int barisB = posisiB / kolom;
        int kolomB = posisiB % kolom;
        int tileB = papan[posisiB];
        if (kolomB > 0 && posisiB - 1 != posisiA) total += kanan[papan[posisiB - 1]][tileB];
        if (kolomB < kolom - 1 && posisiB + 1 != posisiA) total += kanan[tileB][papan[posisiB + 1]];
        if (barisB > 0 && posisiB - kolom != posisiA) total += bawah[papan[posisiB - kolom]][tileB];
        if (barisB < baris - 1 && posisiB + kolom != posisiA) total += bawah[tileB][papan[posisiB + kolom]];

        return total;
    }

    /** Menghitung rata-rata biaya sambungan posisi p dengan tetangga-tetangganya. */
    public double biayaPosisi(int[] papan, int p) {
        int r = p / kolom;
        int c = p % kolom;
        int id = papan[p];
        double total = 0;
        int cnt = 0;
        if (c > 0) { total += kanan[papan[p - 1]][id]; cnt++; }
        if (c < kolom - 1) { total += kanan[id][papan[p + 1]]; cnt++; }
        if (r > 0) { total += bawah[papan[p - kolom]][id]; cnt++; }
        if (r < baris - 1) { total += bawah[id][papan[p + kolom]]; cnt++; }
        return (cnt > 0) ? total / cnt : 0;
    }

    /** Menukar posisi dua tile pada papan secara in-place. */
    public void tukar(int[] papan, int posisiA, int posisiB) {
        int tmp = papan[posisiA];
        papan[posisiA] = papan[posisiB];
        papan[posisiB] = tmp;
    }
}
