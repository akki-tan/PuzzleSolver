// Pemilik: Adi
public class CompatibilityTable {
    private int[][] kanan, bawah;

    // Buat tabel kosong skor kecocokan kanan dan bawah seukuran jumlahTile x jumlahTile
    public CompatibilityTable(int jumlahTile) {
        kanan = new int[jumlahTile][jumlahTile];
        bawah = new int[jumlahTile][jumlahTile];
    }

    // Ambil matriks skor ketidakcocokan arah kanan
    public int[][] getKanan() { return kanan; }

    // Ambil matriks skor ketidakcocokan arah bawah
    public int[][] getBawah() { return bawah; }
}
