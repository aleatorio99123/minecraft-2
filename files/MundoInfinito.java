import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class MundoInfinito {
    public static final int CHUNK_TAM = 64;
    public static final int ALTURA = 128;
    public long seed;
    public final ConcurrentHashMap<Long, byte[][][]> chunks = new ConcurrentHashMap<>();
    public final Set<Long> chunksModificados = Collections.synchronizedSet(new HashSet<>());

    // Cache rapido 3x3 chunks (192x128x192) para o raycasting ler direto da RAM
    public byte[][][] cacheBlocos = new byte[192][ALTURA][192];
    public int cacheOrigemX = 0;
    public int cacheOrigemZ = 0;
    private int ultimoChunkX = Integer.MIN_VALUE;
    private int ultimoChunkZ = Integer.MIN_VALUE;

    public MundoInfinito(long seed) {
        this.seed = seed;
    }

    public static long chaveChunk(int cx, int cz) {
        return (((long) cx) << 32) | (cz & 0xffffffffL);
    }

    public byte getBloco(int x, int y, int z) {
        if (y < 0 || y >= ALTURA) return 0;
        int cx = Math.floorDiv(x, CHUNK_TAM);
        int cz = Math.floorDiv(z, CHUNK_TAM);
        byte[][][] c = getOuGerarChunk(cx, cz);
        int lx = Math.floorMod(x, CHUNK_TAM);
        int lz = Math.floorMod(z, CHUNK_TAM);
        return c[lx][y][lz];
    }

    public void setBloco(int x, int y, int z, byte id) {
        if (y < 0 || y >= ALTURA) return;
        int cx = Math.floorDiv(x, CHUNK_TAM);
        int cz = Math.floorDiv(z, CHUNK_TAM);
        long chave = chaveChunk(cx, cz);
        byte[][][] c = getOuGerarChunk(cx, cz);
        int lx = Math.floorMod(x, CHUNK_TAM);
        int lz = Math.floorMod(z, CHUNK_TAM);
        c[lx][y][lz] = id;
        chunksModificados.add(chave);

        int rx = x - cacheOrigemX;
        int rz = z - cacheOrigemZ;
        if (rx >= 0 && rx < 192 && rz >= 0 && rz < 192) {
            cacheBlocos[rx][y][rz] = id;
        }
    }

    public byte[][][] getOuGerarChunk(int cx, int cz) {
        long chave = chaveChunk(cx, cz);
        byte[][][] c = chunks.get(chave);
        if (c == null) {
            c = gerarChunk(cx, cz);
            chunks.put(chave, c);
        }
        return c;
    }

    public void atualizarChunksAoRedor(double playerX, double playerZ, int raioChunks) {
        int pcx = Math.floorDiv((int) Math.floor(playerX), CHUNK_TAM);
        int pcz = Math.floorDiv((int) Math.floor(playerZ), CHUNK_TAM);

        for (int dx = -raioChunks; dx <= raioChunks; dx++) {
            for (int dz = -raioChunks; dz <= raioChunks; dz++) {
                getOuGerarChunk(pcx + dx, pcz + dz);
            }
        }

        chunks.keySet().removeIf(chave -> {
            if (chunksModificados.contains(chave)) return false;
            int cx = (int) (chave >> 32);
            int cz = (int) (long) chave;
            return Math.abs(cx - pcx) > raioChunks + 2 || Math.abs(cz - pcz) > raioChunks + 2;
        });
    }

    public void reconstruirCacheRender(double playerX, double playerZ, boolean forcar) {
        int pcx = Math.floorDiv((int) Math.floor(playerX), CHUNK_TAM);
        int pcz = Math.floorDiv((int) Math.floor(playerZ), CHUNK_TAM);

        if (!forcar && pcx == ultimoChunkX && pcz == ultimoChunkZ) return;
        ultimoChunkX = pcx;
        ultimoChunkZ = pcz;

        atualizarChunksAoRedor(playerX, playerZ, 2);

        cacheOrigemX = (pcx - 1) * CHUNK_TAM;
        cacheOrigemZ = (pcz - 1) * CHUNK_TAM;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                byte[][][] c = getOuGerarChunk(pcx + dx, pcz + dz);
                int baseX = (dx + 1) * CHUNK_TAM;
                int baseZ = (dz + 1) * CHUNK_TAM;
                for (int lx = 0; lx < CHUNK_TAM; lx++) {
                    for (int y = 0; y < ALTURA; y++) {
                        System.arraycopy(c[lx][y], 0, cacheBlocos[baseX + lx][y], baseZ, CHUNK_TAM);
                    }
                }
            }
        }
    }

    private byte[][][] gerarChunk(int cx, int cz) {
        byte[][][] c = new byte[CHUNK_TAM][ALTURA][CHUNK_TAM];
        Random rSeed = new Random(seed);
        double offX = rSeed.nextDouble() * 100.0;
        double offZ = rSeed.nextDouble() * 100.0;
        Random rand = new Random(seed ^ (cx * 341873128712L + cz * 132897987541L));
        int nivelAgua = (ALTURA / 2) + 6;

        for (int lx = 0; lx < CHUNK_TAM; lx++) {
            int wx = cx * CHUNK_TAM + lx;
            for (int lz = 0; lz < CHUNK_TAM; lz++) {
                int wz = cz * CHUNK_TAM + lz;
                double n1 = Math.sin((wx + offX) * 0.14) * 4.5 + Math.cos((wz + offZ) * 0.14) * 4.5;
                double n2 = Math.sin((wx + offX) * 0.04) * 8.0 + Math.cos((wz + offZ) * 0.04) * 8.0;
                int chao = (ALTURA / 2) + (int) (n1 + n2);
                chao = Math.max(12, Math.min(ALTURA - 10, chao));

                double clima = Math.sin((wx + offX) * 0.03) + Math.cos((wz + offZ) * 0.03);
                boolean deserto = clima > 0.85;
                boolean neve = clima < -0.85;

                for (int y = 0; y < ALTURA; y++) {
                    if (y == ALTURA - 1) {
                        c[lx][y][lz] = 14;
                    } else if (y > chao + 4) {
                        // Cavernas 3D naturais no subsolo
                        double cav1 = Math.sin((wx + offX) * 0.09) + Math.cos(y * 0.18) + Math.sin((wz + offZ) * 0.09);
                        double cav2 = Math.cos((wx - offZ) * 0.13) + Math.sin((y + wz) * 0.14);
                        if (cav1 > 1.52 && cav2 > 0.42 && y < ALTURA - 4) {
                            c[lx][y][lz] = 0;
                        } else {
                            int rMin = rand.nextInt(100);
                            if (y > ALTURA - 12 && rMin < 4) c[lx][y][lz] = 13;
                            else if (y > ALTURA - 24 && rMin < 6) c[lx][y][lz] = 12;
                            else if (rMin < 9) c[lx][y][lz] = 11;
                            else c[lx][y][lz] = 3;
                        }
                    } else if (y > chao) {
                        c[lx][y][lz] = (byte) (deserto ? 8 : 2);
                    } else if (y == chao) {
                        if (chao >= nivelAgua - 1 || deserto) c[lx][y][lz] = 8;
                        else if (neve) c[lx][y][lz] = 22;
                        else c[lx][y][lz] = 1;
                    } else if (y >= nivelAgua && y < chao) {
                        c[lx][y][lz] = 6;
                    }
                }
            }
        }

        // Piramide no deserto com bloco de ouro no centro
        if (c[32][ALTURA / 2][32] == 8 && rand.nextInt(3) == 0) {
            int baseY = -1;
            for (int y = 10; y < nivelAgua - 2; y++) {
                if (c[32][y][32] == 8) { baseY = y; break; }
            }
            if (baseY > 12) {
                for (int degrau = 0; degrau < 6; degrau++) {
                    int r = 6 - degrau;
                    int py = baseY - degrau;
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            boolean borda = (Math.abs(dx) == r || Math.abs(dz) == r);
                            c[32 + dx][py][32 + dz] = (byte) (borda ? 8 : 0);
                        }
                    }
                }
                c[32][baseY][32] = 12;
            }
        }

        // Arvores variadas, flores e cactos
        for (int lx = 2; lx < CHUNK_TAM - 2; lx++) {
            for (int lz = 2; lz < CHUNK_TAM - 2; lz++) {
                if (cx == 0 && cz == 0 && Math.abs(lx) < 4 && Math.abs(lz) < 4) continue;
                for (int y = 6; y < ALTURA - 2; y++) {
                    byte b = c[lx][y][lz];
                    if (b == 1 || b == 22) {
                        int chance = rand.nextInt(100);
                        if (chance < 1 && y - 7 >= 0) {
                            int altTronco = 3 + rand.nextInt(3);
                            for (int fy = y - altTronco - 1; fy <= y - altTronco + 1; fy++)
                                for (int fx = lx - 1; fx <= lx + 1; fx++)
                                    for (int fz = lz - 1; fz <= lz + 1; fz++)
                                        if (c[fx][fy][fz] == 0) c[fx][fy][fz] = 5;
                            c[lx][y - altTronco - 2][lz] = 5;
                            for (int ty = 1; ty <= altTronco; ty++) c[lx][y - ty][lz] = 4;
                        } else if (b == 1 && chance < 12) c[lx][y - 1][lz] = 7;
                        break;
                    } else if (b == 8 && y < nivelAgua - 1) {
                        if (rand.nextInt(100) < 2 && y - 3 >= 0) {
                            c[lx][y - 1][lz] = 10;
                            c[lx][y - 2][lz] = 10;
                        }
                        break;
                    } else if (b != 0) break;
                }
            }
        }
        return c;
    }
}