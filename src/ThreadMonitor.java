// Pemilik: Adi
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public class ThreadMonitor {
    private long waktuNol;
    private long[] waktuMulai, waktuSelesai;
    private List<List<String>> logThread;

    // Siapkan penampung waktu dan log skor untuk sejumlah thread
    public ThreadMonitor(int jumlahThread) {
        waktuNol = System.nanoTime();
        waktuMulai = new long[jumlahThread];
        waktuSelesai = new long[jumlahThread];
        logThread = new ArrayList<>();
        for (int t = 0; t < jumlahThread; t++) logThread.add(new ArrayList<>());
    }

    // tiap thread hanya menulis ke slot miliknya sendiri, jadi tanpa lock

    // Catat waktu mulai eksekusi thread
    public void mulai(int idThread) {
        waktuMulai[idThread] = System.nanoTime();
    }

    // Catat waktu selesai eksekusi thread
    public void selesai(int idThread) {
        waktuSelesai[idThread] = System.nanoTime();
    }

    // Simpan snapshot waktu, langkah, dan skor thread tanpa lock
    public void catat(int idThread, int langkah, int skor) {
        double waktu = (System.nanoTime() - waktuNol) / 1000000.0;
        logThread.get(idThread).add(idThread + "," + waktu + "," + langkah + "," + skor);
    }

    // Ekspor seluruh catatan skor dan langkah semua thread ke file CSV
    public void simpanCsv(String namaFile) {
        try (PrintWriter csv = new PrintWriter(FolderOutput.path(namaFile))) {
            csv.println("idThread,waktuMs,langkah,skor");
            for (List<String> log : logThread) {
                for (String baris : log) csv.println(baris);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Ekspor rentang waktu mulai dan selesai tiap thread ke file CSV
    public void simpanTimeline(String namaFile) {
        try (PrintWriter csv = new PrintWriter(FolderOutput.path(namaFile))) {
            csv.println("idThread,mulaiMs,selesaiMs");
            for (int t = 0; t < waktuMulai.length; t++) {
                double mulai = (waktuMulai[t] - waktuNol) / 1000000.0;
                double selesai = (waktuSelesai[t] - waktuNol) / 1000000.0;
                csv.println(t + "," + mulai + "," + selesai);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Cetak durasi total dan jumlah catatan tiap thread ke terminal
    public void cetakRingkasan() {
        for (int t = 0; t < waktuMulai.length; t++) {
            double durasi = (waktuSelesai[t] - waktuMulai[t]) / 1000000.0;
            System.out.println("Thread " + t + ": " + durasi + " ms, " + logThread.get(t).size() + " catatan");
        }
    }
}