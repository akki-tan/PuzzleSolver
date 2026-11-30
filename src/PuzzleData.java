// Pemilik: Adi
import java.awt.image.BufferedImage;

public class PuzzleData {
    private BufferedImage[] tiles;
    private int ukuranTile, baris, kolom, jumlahTile;

    // Simpan potongan tile gambar beserta ukuran grid puzzle
    public PuzzleData(BufferedImage[] tiles, int ukuranTile, int baris, int kolom) {
        this.tiles = tiles;
        this.ukuranTile = ukuranTile;
        this.baris = baris;
        this.kolom = kolom;
        this.jumlahTile = baris * kolom;
    }

    // Ambil array gambar tiap tile
    public BufferedImage[] getTiles() { return tiles; }

    // Ambil ukuran sisi piksel tiap tile persegi
    public int getUkuranTile() { return ukuranTile; }

    // Ambil jumlah baris grid puzzle
    public int getBaris() { return baris; }

    // Ambil jumlah kolom grid puzzle
    public int getKolom() { return kolom; }

    // Ambil total jumlah tile (baris x kolom)
    public int getJumlahTile() { return jumlahTile; }
}
