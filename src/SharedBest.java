// Pemilik: Kak Qim
public class SharedBest {
    static int skorTerbaik = Integer.MAX_VALUE;
    static int[] papanTerbaik = null;

    // Simpan papan terbaik baru & kembalikan papan terbaik global (thread-safe)
    public static synchronized int[] sync(int skor, int[] papan) {
        if (papan != null && (skor < skorTerbaik || papanTerbaik == null)) {
            skorTerbaik = skor;
            papanTerbaik = papan.clone();
        }
        return (papanTerbaik != null) ? papanTerbaik.clone() : null;
    }

    // Ambil papan terbaik global saat ini
    public static synchronized int[] getPapanTerbaik() { return papanTerbaik; }

    // Ambil skor terbaik global saat ini
    public static synchronized int getSkorTerbaik() { return skorTerbaik; }

    // Reset skor dan papan terbaik sebelum mulai sesi baru
    public static synchronized void reset() {
        skorTerbaik = Integer.MAX_VALUE;
        papanTerbaik = null;
    }
}
