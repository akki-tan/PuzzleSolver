// Pemilik: Kak Qim
public class Solver {
    private int[][] kanan, bawah;
    private int baris, kolom;
    private ThreadMonitor monitor;
    private LiveViewer viewer;
    private int[][] topKanan, topKiri, topBawah, topAtas;
    private int[] secondKanan, secondKiri, secondBawah, secondAtas;
    private double[] keunikanTile;
    private double batasUnik;
    private int kMax;

    public Solver(CompatibilityTable tabel, int baris, int kolom) {
        this.kanan = tabel.getKanan();
        this.bawah = tabel.getBawah();
        this.baris = baris;
        this.kolom = kolom;
        bangunTopKandidat();
    }

    public void pasangPemantau(ThreadMonitor monitor, LiveViewer viewer) {
        this.monitor = monitor;
        this.viewer = viewer;
    }

    private void bangunTopKandidat() {
        int n = kanan.length;
        kMax = Math.min(8, Math.max(0, n - 1));
        if (kMax == 0) {
            return;
        }
        topKanan = new int[n][kMax];
        topKiri = new int[n][kMax];
        topBawah = new int[n][kMax];
        topAtas = new int[n][kMax];
        secondKanan = new int[n];
        secondKiri = new int[n];
        secondBawah = new int[n];
        secondAtas = new int[n];
        keunikanTile = new double[n];

        double[] semuaUnik = new double[n];
        for (int t = 0; t < n; t++) {
            double r1 = isiTop(t, kanan, true, topKanan[t], secondKanan);
            double r2 = isiTop(t, kanan, false, topKiri[t], secondKiri);
            double r3 = isiTop(t, bawah, true, topBawah[t], secondBawah);
            double r4 = isiTop(t, bawah, false, topAtas[t], secondAtas);
            double terbaik = Math.min(Math.min(r1, r2), Math.min(r3, r4));
            keunikanTile[t] = terbaik;
            semuaUnik[t] = terbaik;
        }
        java.util.Arrays.sort(semuaUnik);
        batasUnik = semuaUnik[Math.max(0, n / 4 - 1)];
    }

    private double isiTop(int t, int[][] tabel, boolean barisTetap, int[] tujuan, int[] secondOut) {
        int n = tabel.length;
        int[] bestSkor = new int[kMax];
        int[] bestId = new int[kMax];
        for (int i = 0; i < kMax; i++) {
            bestSkor[i] = Integer.MAX_VALUE;
            bestId[i] = -1;
        }

        for (int u = 0; u < n; u++) {
            if (u == t) continue;
            int s = barisTetap ? tabel[t][u] : tabel[u][t];
            if (s < bestSkor[kMax - 1]) {
                int pos = kMax - 1;
                while (pos > 0 && s < bestSkor[pos - 1]) {
                    bestSkor[pos] = bestSkor[pos - 1];
                    bestId[pos] = bestId[pos - 1];
                    pos--;
                }
                bestSkor[pos] = s;
                bestId[pos] = u;
            }
        }
        System.arraycopy(bestId, 0, tujuan, 0, kMax);
        secondOut[t] = (kMax >= 2) ? bestSkor[1] : bestSkor[0];
        if (kMax >= 2) {
            return (bestSkor[0] + 40.0) / (bestSkor[1] + 40.0);
        }
        return 1.0;
    }

    public int[] anneal(int[] papanAwal, long seed, boolean pakaiBerbagi, int jedaSync, int idThread) {
        java.util.Random rand = new java.util.Random(seed + idThread);
        int n = papanAwal.length;
        if (n < 2) {
            return papanAwal.clone();
        }

        if (viewer != null) viewer.update(idThread, papanAwal, hitungSkor(papanAwal), "papan acak (awal)");
        int[] daftarJangkar = pilihDaftarJangkar(papanAwal, 4);
        double noise = (idThread == 0) ? 0.0 : 0.02;
        int[] papan = null;
        int skor = Integer.MAX_VALUE;
        int indeksTerpilih = 0;
        for (int i = 0; i < daftarJangkar.length; i++) {
            if (viewer != null) viewer.mulaiJangkar(idThread, i + 1, daftarJangkar.length);
            int[] kandidat = bangunBebasDanPotong(daftarJangkar[i], rand, noise, idThread);
            int s = hitungSkor(kandidat);
            if (viewer != null) viewer.selesaiJangkar(idThread, i + 1, s);
            if (papan == null || s < skor) {
                skor = s;
                papan = kandidat;
                indeksTerpilih = i;
            }
        }
        if (viewer != null) viewer.pilihJangkar(idThread, indeksTerpilih + 1);
        if (viewer != null) viewer.update(idThread, papan, skor, "susunan awal dari jangkar ke-" + (indeksTerpilih + 1));;
        int skorTerbaik = skor;
        int[] papanTerbaik = papan.clone();

        int[] posisiTile = new int[n];
        for (int i = 0; i < n; i++) {
            posisiTile[papan[i]] = i;
        }

        double jumlahSampel = 0;
        int jumlahUji = 200;
        for (int i = 0; i < jumlahUji; i++) {
            int a = rand.nextInt(n);
            int b = rand.nextInt(n - 1);
            if (b >= a) b++;
            jumlahSampel += Math.abs(hitungSelisihTukar(papan, a, b));
        }
        double rataSelisih = Math.max(1.0, jumlahSampel / jumlahUji);

        int jumlahLangkah = Math.max(20000, n * 800);
        double suhu = Math.max(1.0, rataSelisih * 0.03);
        double suhuAkhir = Math.max(0.5, rataSelisih * 0.0005);
        double faktorTurun = Math.pow(suhuAkhir / suhu, 1.0 / jumlahLangkah);
        int jedaPantau = (jedaSync > 0) ? jedaSync : Math.max(100, jumlahLangkah / 50);

        for (int langkah = 0; langkah < jumlahLangkah; langkah++) {
            int posisiA = rand.nextInt(n);
            int posisiB = -1;

            if (kMax > 0 && rand.nextDouble() < 0.7) {
                posisiB = pilihKandidatTetangga(papan, posisiTile, posisiA, rand);
            }
            if (posisiB < 0 || posisiB == posisiA) {
                posisiB = rand.nextInt(n - 1);
                if (posisiB >= posisiA) posisiB++;
            }

            int selisih = hitungSelisihTukar(papan, posisiA, posisiB);
            boolean terima = (selisih <= 0) || (rand.nextDouble() < Math.exp(-selisih / suhu));

            if (terima) {
                tukar(papan, posisiA, posisiB);
                posisiTile[papan[posisiA]] = posisiA;
                posisiTile[papan[posisiB]] = posisiB;
                skor += selisih;
                if (skor < skorTerbaik) {
                    skorTerbaik = skor;
                    papanTerbaik = papan.clone();
                }
            }

            if (pakaiBerbagi && jedaSync > 0 && (langkah + 1) % jedaSync == 0) {
                int[] dariBersama = SharedBest.sync(skorTerbaik, papanTerbaik);
                if (idThread != 0 && dariBersama != null && langkah >= jumlahLangkah / 2) {
                    int skorBersama = hitungSkor(dariBersama);
                    if (skorBersama < skor) {
                        papan = dariBersama.clone();
                        skor = skorBersama;
                        for (int i = 0; i < n; i++) {
                            posisiTile[papan[i]] = i;
                        }
                        if (skor < skorTerbaik) {
                            skorTerbaik = skor;
                            papanTerbaik = papan.clone();
                        }
                    }
                }
            }

            if ((langkah + 1) % jedaPantau == 0) {
                if (monitor != null) {
                    monitor.catat(idThread, langkah + 1, skor);
                }
                if (viewer != null) {
                    viewer.update(idThread, papan, skor);
                }
            }

            suhu *= faktorTurun;
        }

        papanTerbaik = cobaGeserSiklis(papanTerbaik);
        perbaikiLokal(papanTerbaik);
        papanTerbaik = perbaikiDenganPopDanGeser(papanTerbaik, true);
        papanTerbaik = perbaikiDenganPopDanGeser(papanTerbaik, false);
        perbaikiLokal(papanTerbaik);
        if (pakaiBerbagi) {
            SharedBest.sync(hitungSkor(papanTerbaik), papanTerbaik);
        }
        if (viewer != null) viewer.update(idThread, papanTerbaik, hitungSkor(papanTerbaik), "selesai");
        return papanTerbaik;
    }

    private int[] pilihDaftarJangkar(int[] papanAwal, int jumlah) {
        if (keunikanTile == null) {
            return new int[]{papanAwal[0]};
        }
        int[] daftar = new int[Math.min(jumlah, papanAwal.length)];
        int idx = 0;
        for (int t : papanAwal) {
            if (keunikanTile[t] <= batasUnik) {
                daftar[idx++] = t;
                if (idx == daftar.length) break;
            }
        }
        if (idx == 0) {
            return new int[]{papanAwal[0]};
        }
        return java.util.Arrays.copyOf(daftar, idx);
    }

       private int[] bangunBebasDanPotong(int startTile, java.util.Random rand, double noise, int idThread) {
        int n = baris * kolom;
        int kelonggaran = 4;
        int maxTinggi = baris + kelonggaran;
        int maxLebar = kolom + kelonggaran;
        int H = 2 * maxTinggi + 1;
        int W = 2 * maxLebar + 1;
        int[][] kanvas = new int[H][W];
        for (int r = 0; r < H; r++) {
            for (int c = 0; c < W; c++) {
                kanvas[r][c] = -1;
            }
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
                    if (kanvas[r - 1][c] == -1 && kanvas[r + 1][c] == -1
                            && kanvas[r][c - 1] == -1 && kanvas[r][c + 1] == -1) {
                        continue;
                    }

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

            cacheValid[bestR - 1][bestC] = false;
            cacheValid[bestR + 1][bestC] = false;
            cacheValid[bestR][bestC - 1] = false;
            cacheValid[bestR][bestC + 1] = false;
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
            for (int c = 0; c < kolom + 2; c++) {
                kotak[r][c] = -1;
            }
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

    private int[] perbaikiDenganPopDanGeser(int[] papan, boolean denganGeser) {
        int n = papan.length;
        int[] terbaik = papan.clone();
        int skorMin = hitungSkor(terbaik);

        double[] biaya = new double[n];
        Integer[] urut = new Integer[n];
        double totalBiayaSemua = 0;
        for (int p = 0; p < n; p++) {
            biaya[p] = biayaPosisi(papan, p);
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
            // Ikut hapus tetangga yang sambungannya sangat buruk agar blok salah terangkat bersih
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
            int[] kandidat = isiUlangSetelahGeser(papan, dihapus, g[0], g[1]);
            perbaikiLokal(kandidat);
            int s = hitungSkor(kandidat);
            if (s < skorMin) {
                skorMin = s;
                terbaik = kandidat;
            }
        }
        return terbaik;
    }

    private double biayaPosisi(int[] papan, int p) {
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

    private int[] isiUlangSetelahGeser(int[] papan, boolean[] dihapus, int dr, int dc) {
        int n = papan.length;
        int H = baris + 2;
        int W = kolom + 2;
        int[][] kanvas = new int[H][W];
        for (int r = 0; r < H; r++) {
            for (int c = 0; c < W; c++) {
                kanvas[r][c] = -1;
            }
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
        return isiSelKosong(kanvas, terpakai, terpasang);
    }

    private int[] isiSelKosong(int[][] kanvas, boolean[] terpakai, int terpasang) {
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
                    if (kanvas[r - 1][c] == -1 && kanvas[r + 1][c] == -1
                            && kanvas[r][c - 1] == -1 && kanvas[r][c + 1] == -1) {
                        continue;
                    }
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
            cacheValid[bestR - 1][bestC] = false;
            cacheValid[bestR + 1][bestC] = false;
            cacheValid[bestR][bestC - 1] = false;
            cacheValid[bestR][bestC + 1] = false;
        }

        int[] hasil = new int[n];
        for (int r = 0; r < baris; r++) {
            for (int c = 0; c < kolom; c++) {
                hasil[r * kolom + c] = kanvas[r + 1][c + 1];
            }
        }
        return hasil;
    }

    private void cariTileTerbaikUntukSel(int[][] kanvas, boolean[] terpakai, int r, int c,
                                         int[][] cacheTile, double[][] cacheSkor) {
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
                double pembanding = Math.min(secondKanan[kiri], secondKiri[t]) + 40.0;
                totalNorm += (kanan[kiri][t] + 40.0) / pembanding;
                if (topKanan[kiri][0] == t && topKiri[t][0] == kiri) buddy++;
            }
            if (kananT != -1) {
                double pembanding = Math.min(secondKanan[t], secondKiri[kananT]) + 40.0;
                totalNorm += (kanan[t][kananT] + 40.0) / pembanding;
                if (topKiri[kananT][0] == t && topKanan[t][0] == kananT) buddy++;
            }
            if (atas != -1) {
                double pembanding = Math.min(secondBawah[atas], secondAtas[t]) + 40.0;
                totalNorm += (bawah[atas][t] + 40.0) / pembanding;
                if (topBawah[atas][0] == t && topAtas[t][0] == atas) buddy++;
            }
            if (bawahT != -1) {
                double pembanding = Math.min(secondBawah[t], secondAtas[bawahT]) + 40.0;
                totalNorm += (bawah[t][bawahT] + 40.0) / pembanding;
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

    private int pilihKandidatTetangga(int[] papan, int[] posisiTile, int posisiA, java.util.Random rand) {
        int rA = posisiA / kolom;
        int cA = posisiA % kolom;
        int[] dir = new int[4];
        int cnt = 0;
        if (cA > 0) dir[cnt++] = 0;
        if (cA < kolom - 1) dir[cnt++] = 1;
        if (rA > 0) dir[cnt++] = 2;
        if (rA < baris - 1) dir[cnt++] = 3;
        if (cnt == 0) return -1;

        int d = dir[rand.nextInt(cnt)];
        int k = (rand.nextDouble() < 0.6) ? 0 : rand.nextInt(kMax);
        int kandidatTile;
        if (d == 0) kandidatTile = topKanan[papan[posisiA - 1]][k];
        else if (d == 1) kandidatTile = topKiri[papan[posisiA + 1]][k];
        else if (d == 2) kandidatTile = topBawah[papan[posisiA - kolom]][k];
        else kandidatTile = topAtas[papan[posisiA + kolom]][k];

        return posisiTile[kandidatTile];
    }

    private int[] cobaGeserSiklis(int[] papan) {
        int[] terbaik = papan.clone();
        int skorMin = hitungSkor(terbaik);
        int[] kandidat = new int[papan.length];

        for (int dr = 0; dr < baris; dr++) {
            for (int dc = 0; dc < kolom; dc++) {
                if (dr == 0 && dc == 0) continue;
                for (int r = 0; r < baris; r++) {
                    int nr = (r + dr) % baris;
                    for (int c = 0; c < kolom; c++) {
                        int nc = (c + dc) % kolom;
                        kandidat[nr * kolom + nc] = papan[r * kolom + c];
                    }
                }
                int s = hitungSkor(kandidat);
                if (s < skorMin) {
                    skorMin = s;
                    terbaik = kandidat.clone();
                }
            }
        }
        return terbaik;
    }

    private void perbaikiLokal(int[] papan) {
        int n = papan.length;
        boolean adaPerbaikan = true;
        int batasPutaran = 10;
        while (adaPerbaikan && batasPutaran-- > 0) {
            adaPerbaikan = false;
            if (n <= 256) {
                for (int a = 0; a < n - 1; a++) {
                    for (int b = a + 1; b < n; b++) {
                        if (hitungSelisihTukar(papan, a, b) < 0) {
                            tukar(papan, a, b);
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
                            if (b != a && hitungSelisihTukar(papan, a, b) < 0) {
                                tukar(papan, a, b);
                                posisiTile[papan[a]] = a;
                                posisiTile[papan[b]] = b;
                                adaPerbaikan = true;
                            }
                        }
                    }
                }

                // Cek semua pasangan di antara 220 posisi dengan sambungan terburuk
                double[] biaya = new double[n];
                Integer[] urut = new Integer[n];
                for (int p = 0; p < n; p++) {
                    biaya[p] = biayaPosisi(papan, p);
                    urut[p] = p;
                }
                java.util.Arrays.sort(urut, (x, y) -> Double.compare(biaya[y], biaya[x]));
                int batasUji = Math.min(n, 220);
                for (int i = 0; i < batasUji - 1; i++) {
                    int a = urut[i];
                    for (int j = i + 1; j < batasUji; j++) {
                        int b = urut[j];
                        if (hitungSelisihTukar(papan, a, b) < 0) {
                            tukar(papan, a, b);
                            adaPerbaikan = true;
                        }
                    }
                }
            }
        }
    }

    private int hitungSelisihTukar(int[] papan, int posisiA, int posisiB) {
        int sebelum = skorTetangga(papan, posisiA, posisiB);
        tukar(papan, posisiA, posisiB);
        int sesudah = skorTetangga(papan, posisiA, posisiB);
        tukar(papan, posisiA, posisiB);
        return sesudah - sebelum;
    }

    private int skorTetangga(int[] papan, int posisiA, int posisiB) {
        int total = 0;

        int barisA = posisiA / kolom;
        int kolomA = posisiA % kolom;
        int tileA = papan[posisiA];
        if (kolomA > 0) total += kanan[papan[posisiA - 1]][tileA];
        if (kolomA < kolom - 1) total += kanan[tileA][papan[posisiA + 1]];
        if (barisA > 0) total += bawah[papan[posisiA - kolom]][tileA];
        if (barisA < baris - 1) total += bawah[tileA][papan[posisiA + kolom]];

        int barisB = posisiB / kolom;
        int kolomB = posisiB % kolom;
        int tileB = papan[posisiB];
        if (kolomB > 0 && posisiB - 1 != posisiA) total += kanan[papan[posisiB - 1]][tileB];
        if (kolomB < kolom - 1 && posisiB + 1 != posisiA) total += kanan[tileB][papan[posisiB + 1]];
        if (barisB > 0 && posisiB - kolom != posisiA) total += bawah[papan[posisiB - kolom]][tileB];
        if (barisB < baris - 1 && posisiB + kolom != posisiA) total += bawah[tileB][papan[posisiB + kolom]];

        return total;
    }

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

    public void tukar(int[] papan, int posisiA, int posisiB) {
        int tmp = papan[posisiA];
        papan[posisiA] = papan[posisiB];
        papan[posisiB] = tmp;
    }
}
