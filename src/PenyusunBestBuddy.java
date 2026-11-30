// Pemilik: Kak Qim

/**
 * Menyusun papan awal secara 2D dari tile jangkar menggunakan pertumbuhan bebas
 * berbasis Best-Buddy dan normalisasi Paikin-Tal, lalu memotong jendela terbaik
 * serta mengisi sel kosong yang tersisa.
 */
public class PenyusunBestBuddy {
    private static final double SMOOTHING_PAIKIN_TAL = 40.0;

    private final PenilaiPapan penilai;
    private final TabelKandidat kandidat;

    // Siapkan penilai papan dan tabel kandidat untuk konstruksi awal 2D
    public PenyusunBestBuddy(PenilaiPapan penilai, TabelKandidat kandidat) {
        this.penilai = penilai;
        this.kandidat = kandidat;
    }

    /** Mencoba beberapa tile jangkar dan mengembalikan susunan awal dengan skor terendah. */
    public int[] bangunDariJangkarTerbaik(int[] papanAwal, int maksJangkar, java.util.Random rand,
                                           double noise, int idThread, LiveViewer viewer) {
        int[] daftarJangkar = kandidat.pilihDaftarJangkar(papanAwal, maksJangkar);
        int[] papan = null;
        int skor = Integer.MAX_VALUE;
        int indeksTerpilih = 0;

        for (int i = 0; i < daftarJangkar.length; i++) {
            if (viewer != null) viewer.mulaiJangkar(idThread, i + 1, daftarJangkar.length);
            int[] kandidatPapan = bangunBebasDanPotong(daftarJangkar[i], rand, noise, idThread, viewer);
            int s = penilai.hitungSkor(kandidatPapan);
            if (viewer != null) viewer.selesaiJangkar(idThread, i + 1, s);
            if (papan == null || s < skor) {
                skor = s;
                papan = kandidatPapan;
                indeksTerpilih = i;
            }
        }

        if (viewer != null) {
            viewer.pilihJangkar(idThread, indeksTerpilih + 1);
            viewer.update(idThread, papan, skor, "susunan awal dari jangkar ke-" + (indeksTerpilih + 1));
        }
        return papan;
    }

    /** Menumbuhkan puzzle secara bebas di kanvas berlebih lalu memotong jendela baris x kolom terbaik. */
    public int[] bangunBebasDanPotong(int startTile, java.util.Random rand, double noise,
                                      int idThread, LiveViewer viewer) {
        int baris = penilai.getBaris();
        int kolom = penilai.getKolom();
        int[][] kanan = penilai.getKanan();
        int[][] bawah = penilai.getBawah();

        int n = baris * kolom;
        int kelonggaran = 4;
        int maxTinggi = baris + kelonggaran;
        int maxLebar = kolom + kelonggaran;
        int H = 2 * maxTinggi + 1;
        int W = 2 * maxLebar + 1;
        int[][] kanvas = new int[H][W];
        for (int r = 0; r < H; r++) {
            java.util.Arrays.fill(kanvas[r], -1);
        }

        boolean[] terpakai = new boolean[n];
        int minR = maxTinggi, maxR = maxTinggi;
        int minC = maxLebar, maxC = maxLebar;
        kanvas[minR][minC] = startTile;
        terpakai[startTile] = true;

        double[][] cacheSkor = new double[H][W];
        int[][] cacheTile = new int[H][W];
        boolean[][] cacheValid = new boolean[H][W];
        int langkahTampil = Math.max(1, n / 30);

        for (int terpasang = 1; terpasang < n; terpasang++) {
            int rMulai = maxR - maxTinggi + 1;
            int rAkhir = minR + maxTinggi - 1;
            int cMulai = maxC - maxLebar + 1;
            int cAkhir = minC + maxLebar - 1;

            int bestR = -1, bestC = -1, bestTile = -1;
            double bestPrioritas = Double.MAX_VALUE;

            for (int r = rMulai; r <= rAkhir; r++) {
                for (int c = cMulai; c <= cAkhir; c++) {
                    if (kanvas[r][c] != -1) continue;
                    if (!punyaTetangga(kanvas, r, c)) continue;

                    if (!cacheValid[r][c] || terpakai[cacheTile[r][c]]) {
                        cariTileTerbaikUntukSel(kanvas, terpakai, r, c, cacheTile, cacheSkor);
                        cacheValid[r][c] = true;
                    }

                    double skorSel = cacheSkor[r][c];
                    if (noise > 0) {
                        skorSel *= (1.0 + rand.nextDouble() * noise);
                    }
                    if (skorSel < bestPrioritas) {
                        bestPrioritas = skorSel;
                        bestR = r;
                        bestC = c;
                        bestTile = cacheTile[r][c];
                    }
                }
            }

            kanvas[bestR][bestC] = bestTile;
            terpakai[bestTile] = true;
            if (bestR < minR) minR = bestR;
            if (bestR > maxR) maxR = bestR;
            if (bestC < minC) minC = bestC;
            if (bestC > maxC) maxC = bestC;
            if (viewer != null && terpasang % langkahTampil == 0) {
                viewer.updateKanvas(idThread, kanvas, minR, maxR, minC, maxC);
            }
            tandaiCacheTetanggaBatal(cacheValid, bestR, bestC);
        }

        int batasWinR = Math.max(minR, maxR - baris + 1);
        int batasWinC = Math.max(minC, maxC - kolom + 1);
        int bestWinR = minR, bestWinC = minC;
        int maxIsi = -1;
        long minBiayaWin = Long.MAX_VALUE;

        for (int wr = minR; wr <= batasWinR; wr++) {
            for (int wc = minC; wc <= batasWinC; wc++) {
                int isi = 0;
                long biayaWin = 0;
                for (int r = 0; r < baris; r++) {
                    for (int c = 0; c < kolom; c++) {
                        int t = kanvas[wr + r][wc + c];
                        if (t != -1) {
                            isi++;
                            if (c + 1 < kolom && kanvas[wr + r][wc + c + 1] != -1) {
                                biayaWin += kanan[t][kanvas[wr + r][wc + c + 1]];
                            }
                            if (r + 1 < baris && kanvas[wr + r + 1][wc + c] != -1) {
                                biayaWin += bawah[t][kanvas[wr + r + 1][wc + c]];
                            }
                        }
                    }
                }
                if (isi > maxIsi || (isi == maxIsi && biayaWin < minBiayaWin)) {
                    maxIsi = isi;
                    minBiayaWin = biayaWin;
                    bestWinR = wr;
                    bestWinC = wc;
                }
            }
        }

        int[][] kotak = new int[baris + 2][kolom + 2];
        for (int r = 0; r < baris + 2; r++) {
            java.util.Arrays.fill(kotak[r], -1);
        }
        java.util.Arrays.fill(terpakai, false);
        int jumlahTerpasang = 0;
        for (int r = 0; r < baris; r++) {
            for (int c = 0; c < kolom; c++) {
                int t = kanvas[bestWinR + r][bestWinC + c];
                if (t != -1) {
                    kotak[r + 1][c + 1] = t;
                    terpakai[t] = true;
                    jumlahTerpasang++;
                }
            }
        }

        return isiSelKosong(kotak, terpakai, jumlahTerpasang);
    }

    /** Mengisi sel yang masih kosong pada kanvas berukuran (baris + 2) x (kolom + 2) secara greedy Best-Buddy. */
    public int[] isiSelKosong(int[][] kanvas, boolean[] terpakai, int terpasang) {
        int baris = penilai.getBaris();
        int kolom = penilai.getKolom();
        int n = terpakai.length;
        int H = baris + 2;
        int W = kolom + 2;
        double[][] cacheSkor = new double[H][W];
        int[][] cacheTile = new int[H][W];
        boolean[][] cacheValid = new boolean[H][W];

        while (terpasang < n) {
            int bestR = -1, bestC = -1, bestTile = -1;
            double bestPrioritas = Double.MAX_VALUE;

            for (int r = 1; r <= baris; r++) {
                for (int c = 1; c <= kolom; c++) {
                    if (kanvas[r][c] != -1) continue;
                    if (!punyaTetangga(kanvas, r, c)) continue;

                    if (!cacheValid[r][c] || terpakai[cacheTile[r][c]]) {
                        cariTileTerbaikUntukSel(kanvas, terpakai, r, c, cacheTile, cacheSkor);
                        cacheValid[r][c] = true;
                    }
                    if (cacheSkor[r][c] < bestPrioritas) {
                        bestPrioritas = cacheSkor[r][c];
                        bestR = r;
                        bestC = c;
                        bestTile = cacheTile[r][c];
                    }
                }
            }

            if (bestR == -1) {
                for (int r = 1; r <= baris && bestR == -1; r++) {
                    for (int c = 1; c <= kolom && bestR == -1; c++) {
                        if (kanvas[r][c] == -1) {
                            bestR = r;
                            bestC = c;
                            for (int t = 0; t < n; t++) {
                                if (!terpakai[t]) {
                                    bestTile = t;
                                    break;
                                }
                            }
                        }
                    }
                }
            }

            kanvas[bestR][bestC] = bestTile;
            terpakai[bestTile] = true;
            terpasang++;
            tandaiCacheTetanggaBatal(cacheValid, bestR, bestC);
        }

        int[] hasil = new int[n];
        for (int r = 0; r < baris; r++) {
            for (int c = 0; c < kolom; c++) {
                hasil[r * kolom + c] = kanvas[r + 1][c + 1];
            }
        }
        return hasil;
    }

    // Cari tile terbaik dan skor prioritas terendahnya (Paikin-Tal + Best-Buddy) untuk sel (r, c)
    private void cariTileTerbaikUntukSel(int[][] kanvas, boolean[] terpakai, int r, int c,
                                         int[][] cacheTile, double[][] cacheSkor) {
        int[][] kanan = penilai.getKanan();
        int[][] bawah = penilai.getBawah();
        int[][] topKanan = kandidat.getTopKanan();
        int[][] topKiri = kandidat.getTopKiri();
        int[][] topBawah = kandidat.getTopBawah();
        int[][] topAtas = kandidat.getTopAtas();
        int[] secondKanan = kandidat.getSecondKanan();
        int[] secondKiri = kandidat.getSecondKiri();
        int[] secondBawah = kandidat.getSecondBawah();
        int[] secondAtas = kandidat.getSecondAtas();

        int kiri = kanvas[r][c - 1];
        int kananT = kanvas[r][c + 1];
        int atas = kanvas[r - 1][c];
        int bawahT = kanvas[r + 1][c];

        int jumlahTetangga = 0;
        if (kiri != -1) jumlahTetangga++;
        if (kananT != -1) jumlahTetangga++;
        if (atas != -1) jumlahTetangga++;
        if (bawahT != -1) jumlahTetangga++;

        int bestTile = -1;
        double bestNorm = Double.MAX_VALUE;
        double secondNorm = Double.MAX_VALUE;
        int bestBuddy = 0;
        int n = terpakai.length;

        for (int t = 0; t < n; t++) {
            if (terpakai[t]) continue;
            double totalNorm = 0;
            int buddy = 0;

            if (kiri != -1) {
                double pembanding = Math.min(secondKanan[kiri], secondKiri[t]) + SMOOTHING_PAIKIN_TAL;
                totalNorm += (kanan[kiri][t] + SMOOTHING_PAIKIN_TAL) / pembanding;
                if (topKanan[kiri][0] == t && topKiri[t][0] == kiri) buddy++;
            }
            if (kananT != -1) {
                double pembanding = Math.min(secondKanan[t], secondKiri[kananT]) + SMOOTHING_PAIKIN_TAL;
                totalNorm += (kanan[t][kananT] + SMOOTHING_PAIKIN_TAL) / pembanding;
                if (topKiri[kananT][0] == t && topKanan[t][0] == kananT) buddy++;
            }
            if (atas != -1) {
                double pembanding = Math.min(secondBawah[atas], secondAtas[t]) + SMOOTHING_PAIKIN_TAL;
                totalNorm += (bawah[atas][t] + SMOOTHING_PAIKIN_TAL) / pembanding;
                if (topBawah[atas][0] == t && topAtas[t][0] == atas) buddy++;
            }
            if (bawahT != -1) {
                double pembanding = Math.min(secondBawah[t], secondAtas[bawahT]) + SMOOTHING_PAIKIN_TAL;
                totalNorm += (bawah[t][bawahT] + SMOOTHING_PAIKIN_TAL) / pembanding;
                if (topAtas[bawahT][0] == t && topBawah[t][0] == bawahT) buddy++;
            }

            double rataNorm = totalNorm / jumlahTetangga;
            if (rataNorm < bestNorm) {
                secondNorm = bestNorm;
                bestNorm = rataNorm;
                bestTile = t;
                bestBuddy = buddy;
            } else if (rataNorm < secondNorm) {
                secondNorm = rataNorm;
            }
        }

        double skorSel = bestNorm;
        if (secondNorm < Double.MAX_VALUE) {
            skorSel *= (bestNorm + 0.05) / (secondNorm + 0.05);
        }
        for (int b = 0; b < bestBuddy; b++) skorSel /= 2.0;
        if (jumlahTetangga >= 2) skorSel /= (1.0 + 0.4 * (jumlahTetangga - 1));

        cacheTile[r][c] = bestTile;
        cacheSkor[r][c] = skorSel;
    }

    // Cek apakah sel (r, c) punya minimal satu tetangga yang sudah terisi
    private boolean punyaTetangga(int[][] kanvas, int r, int c) {
        return kanvas[r - 1][c] != -1
                || kanvas[r + 1][c] != -1
                || kanvas[r][c - 1] != -1
                || kanvas[r][c + 1] != -1;
    }

    // Tandai cache 4 sel tetangga agar dihitung ulang setelah sel (r, c) terisi
    private void tandaiCacheTetanggaBatal(boolean[][] cacheValid, int r, int c) {
        cacheValid[r - 1][c] = false;
        cacheValid[r + 1][c] = false;
        cacheValid[r][c - 1] = false;
        cacheValid[r][c + 1] = false;
    }
}
