# Puzzle Solver
Kak Qim: Solver, PenilaiPapan, TabelKandidat, PenyusunBestBuddy, PemolesPapan, ParallelSolver, SharedBest, RaceDemo, QualityChecker, Visualizer, Main
Adi: TileSplitter, EdgeScorer, SerialMatrixBuilder, ParallelMatrixBuilder, PuzzleData, CompatibilityTable, Benchmark, ThreadMonitor, LiveViewer

## Arsitektur Solver (Kak Qim)
- `Solver` — Koordinator utama & loop Simulated Annealing paralel + sinkronisasi `SharedBest`
- `PenilaiPapan` — Perhitungan skor ketidakcocokan tepi, selisih tukar `O(1)`, dan `tukar`
- `TabelKandidat` — Prekomputasi top-8 tetangga per arah, keunikan tile, pemilihan jangkar & kandidat tukar terarah
- `PenyusunBestBuddy` — Konstruksi awal 2D Best-Buddy (normalisasi Paikin-Tal), crop jendela, dan pengisian sel kosong
- `PemolesPapan` — Post-processing: geser siklis, perbaikan lokal (hill-climbing), dan pop-and-shift
