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

    public LiveViewer(PuzzleData data, int jumlahThread) {
        this.data = data;
        papanSalinan = new int[jumlahThread][];
        kanvasSalinan = new int[jumlahThread][][];
        tahapThread = new String[jumlahThread];
        skorThread = new int[jumlahThread];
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

    private synchronized void lepaskanGerbang() {
        if (gerbangLanjut != null) gerbangLanjut.countDown();
    }

    // dipanggil saat annealing, tanpa jeda
    public synchronized void update(int idThread, int[] papan, int skor) {
        papanSalinan[idThread] = papan.clone();
        kanvasSalinan[idThread] = null;
        skorThread[idThread] = skor;
        tahapThread[idThread] = "annealing";
    }

    public void update(int idThread, int[] papan, int skor, String tahap) {
        simpanPapan(idThread, papan, skor, tahap);
        tidur(jedaTahap);
    }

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

    private synchronized void simpanPapan(int idThread, int[] papan, int skor, String tahap) {
        papanSalinan[idThread] = papan.clone();
        kanvasSalinan[idThread] = null;
        skorThread[idThread] = skor;
        tahapThread[idThread] = tahap;
    }

    private synchronized void simpanKanvas(int idThread, int[][] kanvas) {
        kanvasSalinan[idThread] = kanvas;
        tahapThread[idThread] = "menumbuhkan susunan dari jangkar";
    }

    private void tidur(int milidetik) {
        if (milidetik <= 0) return;
        try {
            Thread.sleep(milidetik);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public synchronized String ambilTahap(int idThread) {
        return tahapThread[idThread] == null ? "menunggu" : tahapThread[idThread];
    }

    public synchronized int ambilSkor(int idThread) {
        return skorThread[idThread];
    }

    public synchronized int ambilTerpilih() {
        return terpilih;
    }

    public synchronized String ambilKeterangan() {
        return keterangan;
    }

    public synchronized int ambilSkorTerbaik() {
        int terbaik = Integer.MAX_VALUE;
        for (int t = 0; t < papanSalinan.length; t++) {
            if (papanSalinan[t] != null && skorThread[t] < terbaik) terbaik = skorThread[t];
        }
        return terbaik;
    }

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

            new Timer(100, e -> gambarUlang()).start();
        });
    }

    public void gambarUlang() {
        if (jendela == null) return;
        int terbaik = ambilSkorTerbaik();
        int dipilih = ambilTerpilih();
        labelTerbaik.setText(ambilKeterangan() + " | Skor terbaik antar thread: "
                + (terbaik == Integer.MAX_VALUE ? "-" : terbaik));
        for (int t = 0; t < panel.length; t++) {
            String tanda = (t == dipilih) ? "   >>> DIPILIH (skor terkecil)" : "";
            labelThread[t].setText("Thread " + t + " | " + ambilTahap(t) + " | skor: " + ambilSkor(t) + tanda);
            panel[t].setBorder(t == dipilih ? BorderFactory.createLineBorder(new Color(0, 170, 0), 4) : null);
            panel[t].repaint();
        }
    }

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

        PanelPapan(int idThread) {
            this.idThread = idThread;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            gambarKe(g, idThread, getWidth(), getHeight());
        }
    }
}