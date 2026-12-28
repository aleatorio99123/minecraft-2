import java.util.Random;

public class GeradorMundo {
    public static void gerar(byte[][][] mundo, int largura, int altura, long seed) {
        Random rand = new Random(seed);
        double offX = rand.nextDouble() * 100.0;
        double offZ = rand.nextDouble() * 100.0;
        int nivelAgua = (altura / 2) + 4;

        for (int x = 0; x < largura; x++) {
            for (int z = 0; z < largura; z++) {
                double n1 = Math.sin((x + offX) * 0.14) * 4.5 + Math.cos((z + offZ) * 0.14) * 4.5;
                double n2 = Math.sin((x + offX) * 0.04) * 7.0 + Math.cos((z + offZ) * 0.04) * 7.0;
                int chao = (altura / 2) + (int)(n1 + n2);
                chao = Math.max(8, Math.min(altura - 8, chao));

                double clima = Math.sin((x + offX) * 0.03) + Math.cos((z + offZ) * 0.03);
                boolean deserto = clima > 0.85;
                boolean neve = clima < -0.85;

                for (int y = 0; y < altura; y++) {
                    if (y == altura - 1) {
                        mundo[x][y][z] = 14; // Bedrock
                    } else if (y > chao + 3) {
                        int rMin = rand.nextInt(100);
                        if (y > altura - 8 && rMin < 3) mundo[x][y][z] = 13;
                        else if (y > altura - 16 && rMin < 5) mundo[x][y][z] = 12;
                        else if (rMin < 8) mundo[x][y][z] = 11;
                        else mundo[x][y][z] = 3;
                    } else if (y > chao) {
                        mundo[x][y][z] = (byte) (deserto ? 8 : 2);
                    } else if (y == chao) {
                        if (chao >= nivelAgua - 1 || deserto) mundo[x][y][z] = 8;
                        else if (neve) mundo[x][y][z] = 22; // Bloco de Neve
                        else mundo[x][y][z] = 1;
                    } else if (y >= nivelAgua && y < chao) {
                        mundo[x][y][z] = 6;
                    }
                }
            }
        }

        int numCavernas = Math.max(3, (largura * largura) / 350);
        for (int c = 0; c < numCavernas; c++) {
            double cx = rand.nextInt(largura);
            double cy = nivelAgua + 4 + rand.nextInt(Math.max(4, altura - nivelAgua - 10));
            double cz = rand.nextInt(largura);
            double ang = rand.nextDouble() * Math.PI * 2;
            int passos = Math.min(80, largura / 2);

            for (int p = 0; p < passos; p++) {
                ang += (rand.nextDouble() - 0.5) * 0.6;
                cx += Math.cos(ang) * 1.3;
                cz += Math.sin(ang) * 1.3;
                cy += (rand.nextDouble() - 0.45) * 0.5;
                int raio = 2;
                for (int dx = -raio; dx <= raio; dx++) {
                    for (int dy = -raio; dy <= raio; dy++) {
                        for (int dz = -raio; dz <= raio; dz++) {
                            if (dx * dx + dy * dy + dz * dz <= raio * raio) {
                                int bx = (int) cx + dx, by = (int) cy + dy, bz = (int) cz + dz;
                                if (bx > 1 && bx < largura - 2 && by > nivelAgua + 1 && by < altura - 2 && bz > 1 && bz < largura - 2) {
                                    if (mundo[bx][by][bz] != 6) mundo[bx][by][bz] = 0;
                                }
                            }
                        }
                    }
                }
            }
        }

        for (int x = 3; x < largura - 3; x++) {
            for (int z = 3; z < largura - 3; z++) {
                if (Math.abs(x - largura / 2) < 3 && Math.abs(z - largura / 2) < 3) continue;

                for (int y = 2; y < altura - 2; y++) {
                    byte b = mundo[x][y][z];
                    if (b == 1 || b == 22) {
                        int chance = rand.nextInt(100);
                        if (chance < 1) plantarArvore(mundo, x, y - 1, z);
                        else if (b == 1 && chance < 12 && y - 1 >= 0) mundo[x][y - 1][z] = 7;
                        break;
                    } else if (b == 8 && y < nivelAgua - 1) {
                        if (rand.nextInt(100) < 2 && y - 3 >= 0) {
                            mundo[x][y - 1][z] = 10;
                            mundo[x][y - 2][z] = 10;
                        }
                        break;
                    } else if (b != 0) break;
                }
            }
        }
    }

    private static void plantarArvore(byte[][][] mundo, int x, int baseY, int z) {
        int alturaTronco = 4;
        if (baseY - alturaTronco - 2 < 0) return;

        for (int fy = baseY - alturaTronco - 1; fy <= baseY - alturaTronco + 1; fy++) {
            for (int fx = x - 1; fx <= x + 1; fx++) {
                for (int fz = z - 1; fz <= z + 1; fz++) {
                    if (mundo[fx][fy][fz] == 0) mundo[fx][fy][fz] = 5;
                }
            }
        }
        mundo[x][baseY - alturaTronco - 2][z] = 5;
        for (int ty = 0; ty < alturaTronco; ty++) {
            mundo[x][baseY - ty][z] = 4;
        }
    }
}
