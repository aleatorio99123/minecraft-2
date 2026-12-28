import javax.sound.sampled.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Som {
    private static Clip clipMusica;
    private static float volumeGeral = 0.7f;
    private static List<File> playlist = new ArrayList<>();
    private static int indiceMusica = 0;

    public static void setVolume(float vol) {
        volumeGeral = Math.max(0.0f, Math.min(1.0f, vol));
        aplicarVolumeNoClip(clipMusica, volumeGeral * 0.65f);
    }

    private static void aplicarVolumeNoClip(Clip clip, float ganhoLinear) {
        if (clip != null && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float dB = (ganhoLinear <= 0.001f) ? gain.getMinimum() : (float) (20.0 * Math.log10(ganhoLinear));
            dB = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), dB));
            gain.setValue(dB);
        }
    }

    public static void iniciarPlaylist() {
        carregarArquivosMusica();
        if (playlist.isEmpty()) return;
        Collections.shuffle(playlist);
        tocarProximaMusica();
    }

    private static void carregarArquivosMusica() {
        playlist.clear();
        File pasta = new File("assets").exists() ? new File("assets") : new File("../assets");
        File[] arquivos = pasta.listFiles((dir, nome) -> nome.toLowerCase().endsWith(".wav"));
        if (arquivos != null) {
            for (File f : arquivos) playlist.add(f);
        }
    }

    private static void tocarProximaMusica() {
        if (playlist.isEmpty()) return;
        try {
            if (clipMusica != null) {
                clipMusica.stop();
                clipMusica.close();
            }
            File atual = playlist.get(indiceMusica);
            indiceMusica = (indiceMusica + 1) % playlist.size();

            AudioInputStream audioIn = AudioSystem.getAudioInputStream(atual);
            clipMusica = AudioSystem.getClip();
            clipMusica.open(audioIn);
            aplicarVolumeNoClip(clipMusica, volumeGeral * 0.65f);

            clipMusica.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP && clipMusica.getFramePosition() >= clipMusica.getFrameLength() - 10) {
                    tocarProximaMusica();
                }
            });
            clipMusica.start();
        } catch (Exception e) {
            System.out.println("Aviso de musica: " + e.getMessage());
        }
    }

    private static void tocarSintetizado(double freqIni, double freqFim, int ms, double volBase, boolean ruido) {
        if (volumeGeral <= 0.01f) return;
        new Thread(() -> {
            try {
                float sampleRate = 16000;
                int amostras = (int) (sampleRate * ms / 1000.0);
                byte[] buf = new byte[amostras];
                for (int i = 0; i < amostras; i++) {
                    double prog = (double) i / amostras;
                    double freq = freqIni + (freqFim - freqIni) * prog;
                    double env = (1.0 - prog) * volBase * volumeGeral;
                    double onda = ruido ? (Math.random() * 2 - 1) : Math.sin(2.0 * Math.PI * i * freq / sampleRate);
                    buf[i] = (byte) (onda * env * 127);
                }
                AudioFormat af = new AudioFormat(sampleRate, 8, 1, true, false);
                SourceDataLine sdl = AudioSystem.getSourceDataLine(af);
                sdl.open(af);
                sdl.start();
                sdl.write(buf, 0, buf.length);
                sdl.drain();
                sdl.close();
            } catch (Exception ignored) {}
        }).start();
    }

    public static void tocarPasso() { tocarSintetizado(140, 80, 55, 0.25, true); }
    public static void tocarEfeitoBloco(boolean colocou) {
        if (colocou) tocarSintetizado(240, 380, 80, 0.4, false);
        else tocarSintetizado(190, 90, 110, 0.45, true);
    }
    public static void tocarExplosao() { tocarSintetizado(110, 28, 650, 0.95, true); }
    public static void tocarDano() { tocarSintetizado(320, 110, 160, 0.65, false); }
    public static void tocarComer() { tocarSintetizado(420, 580, 90, 0.4, true); }
}
