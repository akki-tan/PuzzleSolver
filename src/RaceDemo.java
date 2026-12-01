// Pemilik: Kak Qim
public class RaceDemo {
    private int hitungan;
    private int jumlahThread, jumlahTambah;

    // Constructor default: 4 thread dengan 100.000 penambahan
    public RaceDemo() {
        this(4, 100000);
    }

    // Atur jumlah thread dan banyak penambahan untuk demo
    public RaceDemo(int jumlahThread, int jumlahTambah) {
        this.jumlahThread = jumlahThread;
        this.jumlahTambah = jumlahTambah;
    }

    // Demo race condition: tambah counter paralel tanpa lock
    public void jalankanTanpaLock() {
        hitungan = 0;
        Thread[] threads = new Thread[jumlahThread];
        for (int t = 0; t < jumlahThread; t++) {
            threads[t] = new Thread(() -> {
                for (int i = 0; i < jumlahTambah; i++) {
                    hitungan++;
                }
            });
            threads[t].start();
        }
        tungguSemua(threads);
        int seharusnya = jumlahThread * jumlahTambah;
        System.out.println("Tanpa lock  -> hasil: " + hitungan + " (seharusnya: " + seharusnya + ")");
    }

    // Demo aman: tambah counter paralel menggunakan synchronized lock
    public void jalankanDenganLock() {
        hitungan = 0;
        Thread[] threads = new Thread[jumlahThread];
        for (int t = 0; t < jumlahThread; t++) {
            threads[t] = new Thread(() -> {
                for (int i = 0; i < jumlahTambah; i++) {
                    tambahDenganLock();
                }
            });
            threads[t].start();
        }
        tungguSemua(threads);
        int seharusnya = jumlahThread * jumlahTambah;
        System.out.println("Dengan lock -> hasil: " + hitungan + " (seharusnya: " + seharusnya + ")");
    }

    // Naikkan counter satu per satu secara aman dengan synchronized
    private synchronized void tambahDenganLock() {
        hitungan++;
    }

    // Tunggu seluruh thread selesai bekerja
    private void tungguSemua(Thread[] threads) {
        for (Thread th : threads) {
            try {
                th.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
