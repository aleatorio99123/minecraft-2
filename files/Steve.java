public class Steve {
    public double x = 0.5, y = 2.0, z = 0.5;
    public double yaw = 0.0;
    public double velY = 0.0;
    public boolean noChao = false;
    public boolean naAgua = false;
    public double tempoCaminhada = 0;

    public int vida = 20;
    public int fome = 20;
    public int danoTimer = 0;
    public int avisoLimiteAltura = 0;
    private double yInicioQueda = 0;
    private boolean caindo = false;

    public void nascerNoChao(MundoInfinito mundo) {
        this.x = 0.5;
        this.z = 0.5;
        this.velY = 0;
        this.caindo = false;

        for (int by = 0; by < MundoInfinito.ALTURA; by++) {
            byte b = mundo.getBloco(0, by, 0);
            if (ehSolido(b)) {
                this.y = by - 1.5;
                return;
            }
        }
        this.y = 2.0;
    }

    public boolean ehSolido(byte bloco) {
        return bloco != 0 && bloco != 6 && bloco != 7 && bloco != 16;
    }

    private boolean colideComMundo(double nx, double ny, double nz, MundoInfinito mundo) {
        double r = 0.25;
        int minX = (int) Math.floor(nx - r), maxX = (int) Math.floor(nx + r);
        int minY = (int) Math.floor(ny - 0.85), maxY = (int) Math.floor(ny + 0.89);
        int minZ = (int) Math.floor(nz - r), maxZ = (int) Math.floor(nz + r);

        for (int bx = minX; bx <= maxX; bx++) {
            for (int by = minY; by <= maxY; by++) {
                for (int bz = minZ; bz <= maxZ; bz++) {
                    if (by >= 0 && by < MundoInfinito.ALTURA) {
                        if (ehSolido(mundo.getBloco(bx, by, bz))) return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean checarAguaNoPonto(double px, double py, double pz, MundoInfinito mundo) {
        int bx = (int) Math.floor(px);
        int by = (int) Math.floor(py);
        int bz = (int) Math.floor(pz);
        if (by >= 0 && by < MundoInfinito.ALTURA) {
            return mundo.getBloco(bx, by, bz) == 6;
        }
        return false;
    }

    public void levarDano(int qtd) {
        if (danoTimer > 0) return;
        vida = Math.max(0, vida - qtd);
        danoTimer = 35;
        Som.tocarDano();
    }

    public void aplicarFisica(double moveX, double moveZ, boolean pular, MundoInfinito mundo) {
        if (danoTimer > 0) danoTimer--;
        if (avisoLimiteAltura > 0) avisoLimiteAltura--;

        boolean pesNaAgua = checarAguaNoPonto(x, y + 0.75, z, mundo);
        boolean corpoNaAgua = checarAguaNoPonto(x, y + 0.1, z, mundo);
        naAgua = pesNaAgua || corpoNaAgua;
        double fatorAgua = naAgua ? 0.72 : 1.0;

        if (!colideComMundo(x + moveX * fatorAgua, y, z, mundo)) {
            x += moveX * fatorAgua;
        }
        if (!colideComMundo(x, y, z + moveZ * fatorAgua, mundo)) {
            z += moveZ * fatorAgua;
        }

        if (naAgua) {
            caindo = false;
            if (pular) {
                velY = (!corpoNaAgua) ? -0.22 : -0.14;
            } else {
                velY += 0.004;
                if (velY > 0.08) velY = 0.08;
            }
        } else {
            if (pular && noChao) {
                velY = -0.245;
                noChao = false;
            }
            velY += 0.015;
            if (velY > 0.4) velY = 0.4;
        }

        if (colideComMundo(x, y, z, mundo) && !colideComMundo(x, y - 1.0, z, mundo)) {
            y -= 1.0;
            velY = 0;
            noChao = true;
        }

        if (y + velY <= 1.2) {
            y = 1.2;
            velY = 0;
            avisoLimiteAltura = 120;
        } else if (!colideComMundo(x, y + velY, z, mundo)) {
            if (velY > 0 && !caindo) {
                caindo = true;
                yInicioQueda = y;
            }
            y += velY;
            noChao = false;
        } else {
            if (velY > 0) {
                noChao = true;
                if (caindo) {
                    double alturaQueda = y - yInicioQueda;
                    if (alturaQueda > 4.5) {
                        levarDano((int)(alturaQueda - 3.5));
                    }
                    caindo = false;
                }
            }
            velY = 0;
        }

        if (y > MundoInfinito.ALTURA + 2) {
            nascerNoChao(mundo);
        }
    }

    public int checarColisao(double rx, double ry, double rz, double cos, double sin) {
        double dx = rx - x;
        double dz = rz - z;
        double lx = dx * cos + dz * sin;
        double lz = -dx * sin + dz * cos;
        double ly = ry - y;

        double balanco = Math.sin(tempoCaminhada) * 0.25;
        int hit = (danoTimer > 20) ? 0xFF3333 : 0;

        // 1. CABECA (Cabelo, Olhos, Nariz e Barba)
        if (Math.abs(lx) <= 0.22 && Math.abs(lz) <= 0.22 && ly >= -0.85 && ly <= -0.40) {
            if (hit != 0) return hit;
            // Topo do cabelo, nuca e costeletas
            if (ly < -0.74 || lz < -0.14 || (ly < -0.66 && Math.abs(lx) > 0.16)) return 0x3B2314;
            // Rosto (frente: lz > 0.16)
            if (lz > 0.16) {
                // Olhos (branco + pupila azul)
                if (ly >= -0.64 && ly <= -0.58) {
                    if (lx >= -0.15 && lx <= -0.09) return 0xFFFFFF;
                    if (lx > -0.09 && lx <= -0.04) return 0x3B4CCA;
                    if (lx >= 0.04 && lx < 0.09) return 0x3B4CCA;
                    if (lx >= 0.09 && lx <= 0.15) return 0xFFFFFF;
                }
                // Nariz
                if (ly > -0.58 && ly <= -0.51 && Math.abs(lx) <= 0.04) return 0xB5835A;
                // Boca / Barba
                if (ly > -0.49 && ly <= -0.42 && Math.abs(lx) <= 0.11) {
                    if (ly <= -0.45 && Math.abs(lx) <= 0.07) return 0x9E6B43;
                    return 0x4A2E1B;
                }
            }
            return 0xD2A679;
        }

        // 2. TRONCO (Camisa ciano com gola em V e sombreamento)
        if (Math.abs(lx) <= 0.22 && Math.abs(lz) <= 0.12 && ly > -0.40 && ly <= 0.25) {
            if (hit != 0) return hit;
            if (lz > 0.08 && ly < -0.28 && Math.abs(lx) < 0.08) return 0xD2A679; // Gola
            if (Math.abs(lx) > 0.18 || Math.abs(lz) > 0.09) return 0x008B8B; // Borda sombreada
            return 0x00AAAA;
        }

        // 3. BRACOS (Manga curta + antebraco)
        if (Math.abs(lx) > 0.22 && Math.abs(lx) <= 0.34 && ly > -0.40 && ly <= 0.25) {
            double zBraco = (lx > 0) ? balanco : -balanco;
            if (Math.abs(lz - zBraco) <= 0.12) {
                if (hit != 0) return hit;
                if (ly < -0.20) return 0x009696;
                return (ly > 0.15) ? 0xBD9166 : 0xD2A679;
            }
        }

        // 4. PERNAS (Cinto, calca jeans com dobra e botas)
        if (Math.abs(lx) <= 0.22 && ly > 0.25 && ly <= 0.90) {
            double zPerna = (lx > 0) ? -balanco : balanco;
            if (Math.abs(lz - zPerna) <= 0.12) {
                if (hit != 0) return hit;
                if (ly <= 0.31) return 0x2B2B2B; // Cinto
                if (ly > 0.78) return 0x3A3A3A; // Botas
                if (Math.abs(lx) < 0.02) return 0x26266E; // Divisao entre as pernas
                return 0x3B3B98;
            }
        }
        return 0;
    }
}
