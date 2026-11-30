// Pemilik: Kak Qim

/**
 * Menjalankan tahap pemolesan akhir (post-processing) setelah Simulated Annealing:
 * pergeseran siklis global, hill-climbing lokal, dan penghapusan-pengisian ulang
 * gugus tile terburuk (pop-and-shift).
 */
public class PemolesPapan {
    private final PenilaiPapan penilai;
    private final TabelKandidat kandidat;
    private final PenyusunBestBuddy penyusun;

    // Siapkan penilai, tabel kandidat, dan penyusun untuk tahap pemolesan akhir
    public PemolesPapan(PenilaiPapan penilai, TabelKandidat kandidat, PenyusunBestBuddy penyusun) {
        this.penilai = penilai;
        this.kandidat = kandidat;
        this.penyusun = penyusun;
    }

    /** Menjalankan seluruh urutan pemolesan dan mengembalikan papan terbaik. */
    public int[] poles(int[] papanTerbaik) {
        int[] hasil = cobaGeserSiklis(papanTerbaik);
        perbaikiLokal(hasil);
        hasil = perbaikiDenganPopDanGeser(hasil, true);
        hasil = perbaikiDenganPopDanGeser(hasil, false);
        perbaikiLokal(hasil);
        return hasil;
    }

    // Coba semua geseran melingkar (dr, dc) untuk meluruskan gambar yang offset
    private int[] cobaGeserSiklis(int[] papan) {
        int baris = penilai.getBaris();
        int kolom = penilai.getKolom();
        int[] terbaik = papan.clone();
        int skorMin = penilai.hitungSkor(terbaik);
        int[] kandidatPapan = new int[papan.length];

        for (int dr = 0; dr < baris; dr++) {
            for (int dc = 0; dc < kolom; dc++) {
                if (dr == 0 && dc == 0) continue;
                for (int r = 0; r < baris; r++) {
                    int nr = (r + dr) % baris;
                    for (int c = 0; c < kolom; c++) {
                        int nc = (c + dc) % kolom;
                        kandidatPapan[nr * kolom + nc] = papan[r * kolom + c];
                    }
                }
                int s = penilai.hitungSkor(kandidatPapan);
                if (s < skorMin) {
                    skorMin = s;
                    terbaik = kandidatPapan.clone();
                }
            }
        }
        return terbaik;
    }

    // Lakukan hill-climbing tukar dua tile yang langsung menurunkan skor
    private void perbaikiLokal(int[] papan) {
        int baris = penilai.getBaris();
        int kolom = penilai.getKolom();
        int kMax = kandidat.getKMax();
        int[][] topKanan = kandidat.getTopKanan();
        int[][] topKiri = kandidat.getTopKiri();
        int[][] topBawah = kandidat.getTopBawah();
        int[][] topAtas = kandidat.getTopAtas();

        int n = papan.length;
        boolean adaPerbaikan = true;
        int batasPutaran = 10;
        while (adaPerbaikan && batasPutaran-- > 0) {
            adaPerbaikan = false;
            if (n <= 256) {
                for (int a = 0; a < n - 1; a++) {
                    for (int b = a + 1; b < n; b++) {
                        if (penilai.hitungSelisihTukar(papan, a, b) < 0) {
                            penilai.tukar(papan, a, b);
                            adaPerbaikan = true;
                        }
                    }
                }
            } else {
                int[] posisiTile = new int[n];
                for (int i = 0; i < n; i++) posisiTile[papan[i]] = i;
                for (int a = 0; a < n; a++) {
                    int rA = a / kolom;
                    int cA = a % kolom;
                    for (int d = 0; d < 4; d++) {
                        int[] daftar = null;
                        if (d == 0 && cA > 0) daftar = topKanan[papan[a - 1]];
                        else if (d == 1 && cA < kolom - 1) daftar = topKiri[papan[a + 1]];
                        else if (d == 2 && rA > 0) daftar = topBawah[papan[a - kolom]];
                        else if (d == 3 && rA < baris - 1) daftar = topAtas[papan[a + kolom]];
                        if (daftar == null) continue;
                        for (int k = 0; k < kMax; k++) {
                            int b = posisiTile[daftar[k]];
                            if (b != a && penilai.hitungSelisihTukar(papan, a, b) < 0) {
                                penilai.tukar(papan, a, b);
                                posisiTile[papan[a]] = a;
                                posisiTile[papan[b]] = b;
                                adaPerbaikan = true;
                            }
                        }
                    }
                }

                // Cek semua pasangan di antara 220 posisi dengan sambungan terburuk.
                double[] biaya = new double[n];
                Integer[] urut = new Integer[n];
                for (int p = 0; p < n; p++) {
                    biaya[p] = penilai.biayaPosisi(papan, p);
                    urut[p] = p;
                }
                java.util.Arrays.sort(urut, (x, y) -> Double.compare(biaya[y], biaya[x]));
                int batasUji = Math.min(n, 220);
                for (int i = 0; i < batasUji - 1; i++) {
                    int a = urut[i];
                    for (int j = i + 1; j < batasUji; j++) {
                        int b = urut[j];
                        if (penilai.hitungSelisihTukar(papan, a, b) < 0) {
                            penilai.tukar(papan, a, b);
                            adaPerbaikan = true;
                        }
                    }
                }
            }
        }
    }

    // Cabut tile/blok dengan sambungan terburuk, geser papan jika aktif, lalu isi ulang
    private int[] perbaikiDenganPopDanGeser(int[] papan, boolean denganGeser) {
        int baris = penilai.getBaris();
        int kolom = penilai.getKolom();
        int[][] kanan = penilai.getKanan();
        int[][] bawah = penilai.getBawah();

        int n = papan.length;
        int[] terbaik = papan.clone();
        int skorMin = penilai.hitungSkor(terbaik);

        double[] biaya = new double[n];
        Integer[] urut = new Integer[n];
        double totalBiayaSemua = 0;
        for (int p = 0; p < n; p++) {
            biaya[p] = penilai.biayaPosisi(papan, p);
            totalBiayaSemua += biaya[p];
            urut[p] = p;
        }
        double rataBiaya = totalBiayaSemua / n;
        java.util.Arrays.sort(urut, (a, b) -> Double.compare(biaya[b], biaya[a]));

        boolean[] dihapus = new boolean[n];
        int jumlahPop = denganGeser ? Math.max(4, n / 7) : Math.max(4, n / 12);
        int batasMaxPop = Math.max(4, n / 4);
        int terhapus = 0;

        for (int i = 0; i < jumlahPop && terhapus < batasMaxPop; i++) {
            int p = urut[i];
            if (!dihapus[p]) {
                dihapus[p] = true;
                terhapus++;
            }
            // Ikut hapus tetangga yang sambungannya sangat buruk agar blok salah terangkat bersih.
            int r = p / kolom;
            int c = p % kolom;
            if (c > 0 && !dihapus[p - 1] && kanan[papan[p - 1]][papan[p]] > rataBiaya * 2.0 && terhapus < batasMaxPop) {
                dihapus[p - 1] = true;
                terhapus++;
            }
            if (c < kolom - 1 && !dihapus[p + 1] && kanan[papan[p]][papan[p + 1]] > rataBiaya * 2.0 && terhapus < batasMaxPop) {
                dihapus[p + 1] = true;
                terhapus++;
            }
            if (r > 0 && !dihapus[p - kolom] && bawah[papan[p - kolom]][papan[p]] > rataBiaya * 2.0 && terhapus < batasMaxPop) {
                dihapus[p - kolom] = true;
                terhapus++;
            }
            if (r < baris - 1 && !dihapus[p + kolom] && bawah[papan[p]][papan[p + kolom]] > rataBiaya * 2.0 && terhapus < batasMaxPop) {
                dihapus[p + kolom] = true;
                terhapus++;
            }
        }

        java.util.List<int[]> daftarGeser = new java.util.ArrayList<>();
        if (denganGeser) {
            for (int dr = -2; dr <= 2; dr++) {
                for (int dc = -2; dc <= 2; dc++) {
                    daftarGeser.add(new int[]{dr, dc});
                }
            }
            daftarGeser.add(new int[]{3, 0});
            daftarGeser.add(new int[]{-3, 0});
            daftarGeser.add(new int[]{0, 3});
            daftarGeser.add(new int[]{0, -3});
        } else {
            daftarGeser.add(new int[]{0, 0});
        }

        for (int[] g : daftarGeser) {
            int[] kandidatPapan = isiUlangSetelahGeser(papan, dihapus, g[0], g[1]);
            perbaikiLokal(kandidatPapan);
            int s = penilai.hitungSkor(kandidatPapan);
            if (s < skorMin) {
                skorMin = s;
                terbaik = kandidatPapan;
            }
        }
        return terbaik;
    }

    // Geser tile yang tersisa sejauh (dr, dc) lalu tambal sel kosong memakai Best-Buddy
    private int[] isiUlangSetelahGeser(int[] papan, boolean[] dihapus, int dr, int dc) {
        int baris = penilai.getBaris();
        int kolom = penilai.getKolom();
        int n = papan.length;
        int H = baris + 2;
        int W = kolom + 2;
        int[][] kanvas = new int[H][W];
        for (int r = 0; r < H; r++) {
            java.util.Arrays.fill(kanvas[r], -1);
        }

        boolean[] terpakai = new boolean[n];
        int terpasang = 0;
        for (int r = 0; r < baris; r++) {
            for (int c = 0; c < kolom; c++) {
                int p = r * kolom + c;
                if (dihapus[p]) continue;
                int nr = r + dr;
                int nc = c + dc;
                if (nr >= 0 && nr < baris && nc >= 0 && nc < kolom) {
                    kanvas[nr + 1][nc + 1] = papan[p];
                    terpakai[papan[p]] = true;
                    terpasang++;
                }
            }
        }
        return penyusun.isiSelKosong(kanvas, terpakai, terpasang);
    }
}
