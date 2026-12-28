import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public class SaveMundo {
    public static final String PASTA = "saved_worlds";
    private static final int ASSINATURA = 0x4D494E49; // "MINI" (Mundo Infinito)

    public static File getPasta() {
        File dir = new File(PASTA);
        if (!dir.exists() && new File("../files").exists()) {
            dir = new File("../" + PASTA);
        }
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static List<String> listarMundos() {
        List<String> lista = new ArrayList<>();
        File[] arquivos = getPasta().listFiles((d, name) -> name.endsWith(".mine2"));
        if (arquivos != null) {
            for (File f : arquivos) {
                lista.add(f.getName().replace(".mine2", ""));
            }
        }
        return lista;
    }

    public static boolean deletarMundo(String nome) {
        File f = new File(getPasta(), nome + ".mine2");
        return f.exists() && f.delete();
    }

    public static boolean salvar(String nome, Minecraft jogo) {
        File f = new File(getPasta(), nome + ".mine2");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(new FileOutputStream(f))))) {
            out.writeInt(ASSINATURA);
            out.writeLong(jogo.seedAtual);
            out.writeDouble(jogo.tempoDia);
            out.writeDouble(jogo.steve.x);
            out.writeDouble(jogo.steve.y);
            out.writeDouble(jogo.steve.z);
            out.writeDouble(jogo.steve.yaw);
            out.writeDouble(jogo.pitch);
            out.writeInt(jogo.steve.vida);
            out.writeInt(jogo.steve.fome);
            out.writeBoolean(jogo.modoCriativo);

            for (int i = 0; i < 9; i++) out.writeByte(jogo.hotbar[i]);
            for (int i = 0; i < 24; i++) out.writeInt(jogo.qtdItens[i]);

            out.writeInt(jogo.tochas.size());
            for (int[] t : jogo.tochas) {
                out.writeInt(t[0]);
                out.writeInt(t[1]);
                out.writeInt(t[2]);
            }

            // Salva apenas os chunks modificados
            List<Long> mods = new ArrayList<>(jogo.mundo.chunksModificados);
            out.writeInt(mods.size());
            for (Long chave : mods) {
                byte[][][] c = jogo.mundo.chunks.get(chave);
                if (c != null) {
                    out.writeLong(chave);
                    for (int x = 0; x < MundoInfinito.CHUNK_TAM; x++) {
                        for (int y = 0; y < MundoInfinito.ALTURA; y++) {
                            out.write(c[x][y]);
                        }
                    }
                }
            }
            out.writeInt(ASSINATURA);
            return true;
        } catch (Exception e) {
            System.out.println("Erro ao salvar: " + e.getMessage());
            return false;
        }
    }

    public static boolean carregar(String nome, Minecraft jogo) {
        File f = new File(getPasta(), nome + ".mine2");
        if (!f.exists()) return false;

        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(f))))) {
            if (in.readInt() != ASSINATURA) return false;
            long seed = in.readLong();
            double tempoDia = in.readDouble();
            double sx = in.readDouble();
            double sy = in.readDouble();
            double sz = in.readDouble();
            double syaw = in.readDouble();
            double spitch = in.readDouble();
            int vida = in.readInt();
            int fome = in.readInt();
            boolean criativo = in.readBoolean();

            byte[] hb = new byte[9];
            for (int i = 0; i < 9; i++) hb[i] = in.readByte();
            int[] itens = new int[24];
            for (int i = 0; i < 24; i++) itens[i] = in.readInt();

            int qtdTochas = in.readInt();
            List<int[]> novasTochas = new ArrayList<>();
            for (int i = 0; i < qtdTochas; i++) {
                novasTochas.add(new int[]{in.readInt(), in.readInt(), in.readInt()});
            }

            MundoInfinito novoMundo = new MundoInfinito(seed);
            int qtdChunks = in.readInt();
            for (int i = 0; i < qtdChunks; i++) {
                long chave = in.readLong();
                byte[][][] c = new byte[MundoInfinito.CHUNK_TAM][MundoInfinito.ALTURA][MundoInfinito.CHUNK_TAM];
                for (int x = 0; x < MundoInfinito.CHUNK_TAM; x++) {
                    for (int y = 0; y < MundoInfinito.ALTURA; y++) {
                        in.readFully(c[x][y]);
                    }
                }
                novoMundo.chunks.put(chave, c);
                novoMundo.chunksModificados.add(chave);
            }
            if (in.readInt() != ASSINATURA) return false;

            jogo.seedAtual = seed;
            jogo.tempoDia = tempoDia;
            jogo.mundo = novoMundo;
            jogo.mundo.atualizarChunksAoRedor(sx, sz, 2);
            jogo.modoCriativo = criativo;
            jogo.hotbar = hb;
            jogo.qtdItens = itens;
            jogo.tochas = novasTochas;
            jogo.steve.x = sx;
            jogo.steve.y = sy;
            jogo.steve.z = sz;
            jogo.steve.yaw = syaw;
            jogo.steve.velY = 0;
            jogo.steve.vida = vida;
            jogo.steve.fome = fome;
            jogo.pitch = spitch;
            return true;
        } catch (Exception e) {
            System.out.println("Save corrompido ou invalido: " + e.getMessage());
            return false;
        }
    }
}
