// Pemilik: Adi
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class LiveViewer {
    private PuzzleData data;
    private volatile JFrame jendela;
    private volatile JButton tombolLanjut;
    private JLabel labelTerbaik;
    private JLabel[] labelThread;
    private PanelPapan[] panel;
    private int[][] papanSalinan;
    private int[][][] kanvasSalinan;
    private String[] tahapThread;
    private int[] skorThread;
    private int jedaKanvas = 0;
    private int jedaTahap = 0;
    private String keterangan = "";
    private int terpilih = -1;
    private CountDownLatch gerbangLanjut;
    private volatile boolean ditutup = false;
    private Timer pengatur;
    private int[] jangkarKe;
    private int[] jangkarDari;
    private int[] jangkarDipilih;
    private int[][] skorJangkar;

    // Siapkan buffer salinan papan dan data jangkar untuk tiap thread
    public LiveViewer(PuzzleData data, int jumlahThread) {
        this.data = data;
        papanSalinan = new int[jumlahThread][];
        kanvasSalinan = new int[jumlahThread][][];
        tahapThread = new String[jumlahThread];
        skorThread = new int[jumlahThread];
        jangkarKe = new int[jumlahThread];
        jangkarDari = new int[jumlahThread];
        jangkarDipilih = new int[jumlahThread];
        skorJangkar = new int[jumlahThread][16];
    }

    // jeda (milidetik) supaya prosesnya terlihat: tiap potret kanvas, dan tiap pergantian tahap
    public void setJeda(int jedaKanvas, int jedaTahap) {
        this.jedaKanvas = jedaKanvas;
        this.jedaTahap = jedaTahap;
    }

    // dipanggil sebelum tiap jalan baru, sekaligus menghapus tanda "dipilih" dari jalan sebelumnya
    public synchronized void setKeterangan(String keterangan) {
        this.keterangan = keterangan;
        this.terpilih = -1;
        Arrays.fill(jangkarDari, 0);
    }

    // tandai thread yang papannya sama dengan hasil akhir yang dipilih
    public synchronized void tandaiTerpilih(int[] hasil) {
        terpilih = -1;
        for (int t = 0; t < papanSalinan.length; t++) {
            if (papanSalinan[t] != null && Arrays.equals(papanSalinan[t], hasil)) {
                terpilih = t;
                return;
            }
        }
    }

    // tahan program sampai tombol "Lanjut" di jendela ditekan (tidak menahan kalau jendela belum ada atau sudah ditutup)
    public void tungguLanjut(String teksTombol) {
        if (jendela == null || tombolLanjut == null || ditutup) return;
        CountDownLatch latch = new CountDownLatch(1);
        synchronized (this) {
            gerbangLanjut = latch;
        }
        SwingUtilities.invokeLater(() -> {
            tombolLanjut.setText(teksTombol);
            tombolLanjut.setEnabled(true);
        });
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Lepaskan tahanan tungguLanjut setelah tombol ditekan atau jendela ditutup
    private synchronized void lepaskanGerbang() {
        if (gerbangLanjut != null) gerbangLanjut.countDown();
    }

    // Catat dimulainya percobaan salah satu tile jangkar pada thread
    public synchronized void mulaiJangkar(int idThread, int ke, int dari) {
        if (ke == 1) {
            Arrays.fill(skorJangkar[idThread], 0);
            jangkarDipilih[idThread] = 0;
        }
        jangkarKe[idThread] = ke;
        jangkarDari[idThread] = dari;
        tahapThread[idThread] = "mencoba jangkar ke-" + ke + " dari " + dari;
    }

    // Simpan skor hasil konstruksi jangkar tertentu
    public synchronized void selesaiJangkar(int idThread, int ke, int skor) {
        if (ke - 1 < skorJangkar[idThread].length) skorJangkar[idThread][ke - 1] = skor;
        tahapThread[idThread] = "jangkar ke-" + ke + " selesai";
    }

    // Tandai nomor jangkar yang dipilih sebagai susunan terbaik
    public synchronized void pilihJangkar(int idThread, int ke) {
        jangkarDipilih[idThread] = ke;
        tahapThread[idThread] = "memilih jangkar ke-" + ke + " (skor terkecil)";
    }

    // dipanggil saat annealing, tanpa jeda
    public synchronized void update(int idThread, int[] papan, int skor) {
        papanSalinan[idThread] = papan.clone();
        kanvasSalinan[idThread] = null;
        skorThread[idThread] = skor;
        tahapThread[idThread] = "annealing";
    }

    // Perbarui papan dengan nama tahap tertentu lalu beri jeda tampil
    public void update(int idThread, int[] papan, int skor, String tahap) {
        simpanPapan(idThread, papan, skor, tahap);
        tidur(jedaTahap);
    }

    // Salin area terisi kanvas pertumbuhan 2D untuk ditampilkan sementara
    public void updateKanvas(int idThread, int[][] kanvas, int minR, int maxR, int minC, int maxC) {
        int[][] salinan = new int[maxR - minR + 1][maxC - minC + 1];
        for (int r = minR; r <= maxR; r++) {
            for (int c = minC; c <= maxC; c++) {
                salinan[r - minR][c - minC] = kanvas[r][c];
            }
        }
        simpanKanvas(idThread, salinan);
        tidur(jedaKanvas);
    }

    // Simpan salinan papan dan status tahap thread secara thread-safe
    private synchronized void simpanPapan(int idThread, int[] papan, int skor, String tahap) {
        papanSalinan[idThread] = papan.clone();
        kanvasSalinan[idThread] = null;
        skorThread[idThread] = skor;
        tahapThread[idThread] = tahap;
    }

    // Simpan salinan kanvas pertumbuhan jangkar secara thread-safe
    private synchronized void simpanKanvas(int idThread, int[][] kanvas) {
        kanvasSalinan[idThread] = kanvas;
        tahapThread[idThread] = "menumbuhkan susunan dari jangkar ke-" + jangkarKe[idThread] + " dari " + jangkarDari[idThread];
    }

    // Beri jeda tidur singkat agar animasi proses mudah dilihat
    private void tidur(int milidetik) {
        if (milidetik <= 0) return;
        try {
            Thread.sleep(milidetik);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Ambil teks tahap aktif pada thread tertentu
    public synchronized String ambilTahap(int idThread) {
        return tahapThread[idThread] == null ? "menunggu" : tahapThread[idThread];
    }

    // Ambil skor terbaru untuk thread tertentu
    public synchronized int ambilSkor(int idThread) {
        return skorThread[idThread];
    }

    // Susun teks label HTML berisi status thread dan daftar skor jangkarnya
    public synchronized String teksLabel(int t, boolean dipilih) {
        String tanda = dipilih ? "   >>> DIPILIH (skor terkecil)" : "";
        String baris1 = "Thread " + t + " | " + ambilTahap(t) + " | skor: " + skorThread[t] + tanda;
        if (jangkarDari[t] == 0) return "<html>" + baris1 + "</html>";
        StringBuilder sb = new StringBuilder("Jangkar:");
        for (int i = 1; i <= jangkarDari[t]; i++) {
            int sk = (i - 1 < skorJangkar[t].length) ? skorJangkar[t][i - 1] : 0;
            sb.append(i == 1 ? " " : " | ").append(i).append("=").append(sk == 0 ? "..." : String.valueOf(sk));
            if (jangkarDipilih[t] == i) sb.append(" (DIPILIH)");
        }
        return "<html>" + baris1 + "<br>" + sb + "</html>";
    }

    // Ambil indeks thread yang hasilnya terpilih sebagai solusi akhir
    public synchronized int ambilTerpilih() {
        return terpilih;
    }

    // Ambil teks keterangan mode saat ini
    public synchronized String ambilKeterangan() {
        return keterangan;
    }

    // Cari skor paling rendah di antara seluruh thread
    public synchronized int ambilSkorTerbaik() {
        int terbaik = Integer.MAX_VALUE;
        for (int t = 0; t < papanSalinan.length; t++) {
            if (papanSalinan[t] != null && skorThread[t] < terbaik) terbaik = skorThread[t];
        }
        return terbaik;
    }

    // Buat dan tampilkan jendela GUI Swing beserta timer pembaruan layar
    public void tampilkan() {
        SwingUtilities.invokeLater(() -> {
            int jumlahThread = papanSalinan.length;
            JFrame jendelaBaru = new JFrame("Puzzle Solver - pemantauan thread");
            jendelaBaru.setLayout(new BorderLayout());

            labelTerbaik = new JLabel("Skor terbaik: -");
            jendelaBaru.add(labelTerbaik, BorderLayout.NORTH);

            JPanel isi = new JPanel(new GridLayout(0, 2, 8, 8));
            labelThread = new JLabel[jumlahThread];
            panel = new PanelPapan[jumlahThread];
            for (int t = 0; t < jumlahThread; t++) {
                labelThread[t] = new JLabel("Thread " + t);
                panel[t] = new PanelPapan(t);
                JPanel sel = new JPanel(new BorderLayout());
                sel.add(labelThread[t], BorderLayout.NORTH);
                sel.add(panel[t], BorderLayout.CENTER);
                isi.add(sel);
            }
            jendelaBaru.add(isi, BorderLayout.CENTER);

            JButton tombol = new JButton("Lanjut");
            tombol.setEnabled(false);
            tombol.addActionListener(e -> {
                tombol.setEnabled(false);
                lepaskanGerbang();
            });
            jendelaBaru.add(tombol, BorderLayout.SOUTH);

            jendelaBaru.addWindowListener(new WindowAdapter() {
                // Tandai jendela ditutup agar gerbang tunggu tidak menahan program
                @Override
                public void windowClosed(WindowEvent e) {
                    ditutup = true;
                    lepaskanGerbang();
                }
            });

            jendelaBaru.setSize(900, 760);
            jendelaBaru.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            tombolLanjut = tombol;
            jendela = jendelaBaru;
            jendelaBaru.setVisible(true);

            pengatur = new Timer(100, e -> gambarUlang());
            pengatur.start();
        });
    }

    // tutup jendela supaya program bisa berhenti sendiri
    public void tutup() {
        SwingUtilities.invokeLater(() -> {
            if (pengatur != null) pengatur.stop();
            if (jendela != null) jendela.dispose();
        });
    }

    // Refresh teks status, border pemenang, dan gambar seluruh panel thread
    public void gambarUlang() {
        if (jendela == null) return;
        int terbaik = ambilSkorTerbaik();
        int dipilih = ambilTerpilih();
        labelTerbaik.setText(ambilKeterangan() + " | Skor terbaik antar thread: "
                + (terbaik == Integer.MAX_VALUE ? "-" : terbaik));
        for (int t = 0; t < panel.length; t++) {
            labelThread[t].setText(teksLabel(t, t == dipilih));
            panel[t].setBorder(t == dipilih ? BorderFactory.createLineBorder(new Color(0, 170, 0), 4) : null);
            panel[t].repaint();
        }
    }

    // Gambar kanvas pertumbuhan 2D atau papan puzzle 1D milik satu thread ke Graphics
    public void gambarKe(Graphics g, int idThread, int lebar, int tinggi) {
        int[] papan;
        int[][] kanvas;
        synchronized (this) {
            papan = papanSalinan[idThread];
            kanvas = kanvasSalinan[idThread];
        }
        BufferedImage[] tiles = data.getTiles();

        if (kanvas != null) {
            int ukuranSel = Math.max(1, Math.min(lebar / kanvas[0].length, tinggi / kanvas.length));
            for (int r = 0; r < kanvas.length; r++) {
                for (int c = 0; c < kanvas[0].length; c++) {
                    int x = c * ukuranSel;
                    int y = r * ukuranSel;
                    if (kanvas[r][c] == -1) {
                        g.setColor(new Color(60, 60, 60));
                        g.fillRect(x, y, ukuranSel - 1, ukuranSel - 1);
                    } else {
                        g.drawImage(tiles[kanvas[r][c]], x, y, ukuranSel, ukuranSel, null);
                    }
                }
            }
            return;
        }

        if (papan == null) return;
        int baris = data.getBaris();
        int kolom = data.getKolom();
        int ukuranSel = Math.max(1, Math.min(lebar / kolom, tinggi / baris));
        for (int p = 0; p < papan.length; p++) {
            int x = (p % kolom) * ukuranSel;
            int y = (p / kolom) * ukuranSel;
            g.drawImage(tiles[papan[p]], x, y, ukuranSel, ukuranSel, null);
        }
    }

    class PanelPapan extends JPanel {
        int idThread;

        // Simpan ID thread yang ditampilkan oleh panel ini
        PanelPapan(int idThread) {
            this.idThread = idThread;
        }

        // Render gambar papan atau kanvas milik thread saat panel digambar ulang
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            gambarKe(g, idThread, getWidth(), getHeight());
        }
    }
}