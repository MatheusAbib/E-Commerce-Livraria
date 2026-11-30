package com.biblioteca.biblioteca_online.service;

import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriter;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;

@Service
public class OtimizacaoImagemService {

    private final Path raiz = Paths.get("uploads")
            .toAbsolutePath().normalize();

    private final int[] larguras = {160, 400, 800};
    private final float[] qualidades = {0.80f, 0.85f, 0.90f};

    public void otimizar(String nomeArquivo) throws IOException {
        Path original = resolverOriginal(nomeArquivo);

        if (!Files.isRegularFile(original)) {
            throw new IOException("Imagem original não encontrada.");
        }

        BufferedImage imagem = lerImagem(original);

        try {
            for (int i = 0; i < larguras.length; i++) {
                Path destino = resolverVersao(nomeArquivo, larguras[i]);

                if (Files.isRegularFile(destino) && Files.size(destino) > 0) {
                    continue;
                }

                Files.createDirectories(destino.getParent());

                BufferedImage reduzida = redimensionar(imagem, larguras[i]);

                try {
                    salvarWebp(reduzida, destino, qualidades[i]);
                } finally {
                    reduzida.flush();
                }
            }
        } finally {
            imagem.flush();
        }
    }

    private BufferedImage lerImagem(Path arquivo) throws IOException {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(arquivo.toFile())) {
            if (entrada == null) {
                throw new IOException("Não foi possível abrir a imagem.");
            }

            Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);

            if (!leitores.hasNext()) {
                throw new IOException("Formato de imagem não suportado.");
            }

            ImageReader leitor = leitores.next();

            try {
                leitor.setInput(entrada, true, true);

                int largura = leitor.getWidth(0);
                int altura = leitor.getHeight(0);

                if (largura <= 0 || altura <= 0
                        || (long) largura * altura > 25000000L) {
                    throw new IOException("Dimensões de imagem inválidas.");
                }

                return leitor.read(0);
            } finally {
                leitor.dispose();
            }
        }
    }

    private BufferedImage redimensionar(
            BufferedImage original,
            int larguraMaxima) {

        int largura = Math.min(original.getWidth(), larguraMaxima);

        int altura = Math.max(1, (int) Math.round(
                original.getHeight() * ((double) largura / original.getWidth())
        ));

        int tipo = original.getColorModel().hasAlpha()
                ? BufferedImage.TYPE_INT_ARGB
                : BufferedImage.TYPE_INT_RGB;

        BufferedImage resultado = new BufferedImage(largura, altura, tipo);

        Graphics2D graphics = resultado.createGraphics();

        try {
            graphics.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC
            );

            graphics.setRenderingHint(
                    RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY
            );

            graphics.drawImage(original, 0, 0, largura, altura, null);
        } finally {
            graphics.dispose();
        }

        return resultado;
    }

    private void salvarWebp(
            BufferedImage imagem,
            Path destino,
            float qualidade) throws IOException {

        Iterator<ImageWriter> escritores =
                ImageIO.getImageWritersByMIMEType("image/webp");

        if (!escritores.hasNext()) {
            throw new IOException("Codificador WebP indisponível.");
        }

        ImageWriter escritor = escritores.next();

        Path temporario = Files.createTempFile(
                destino.getParent(), "capa-", ".tmp"
        );

        try {
            try (ImageOutputStream saida =
                         ImageIO.createImageOutputStream(temporario.toFile())) {

                escritor.setOutput(saida);

                ImageWriteParam parametros = escritor.getDefaultWriteParam();

                parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);

                String[] tipos = parametros.getCompressionTypes();

                if (tipos != null) {
                    for (String tipo : tipos) {
                        if ("Lossy".equalsIgnoreCase(tipo)) {
                            parametros.setCompressionType(tipo);
                            break;
                        }
                    }
                }

                parametros.setCompressionQuality(qualidade);

                escritor.write(
                        null,
                        new javax.imageio.IIOImage(imagem, null, null),
                        parametros
                );
            }

            Files.move(
                    temporario,
                    destino,
                    StandardCopyOption.REPLACE_EXISTING
            );
        } finally {
            escritor.dispose();
            Files.deleteIfExists(temporario);
        }
    }

    private Path resolverOriginal(String nomeArquivo) throws IOException {
        if (nomeArquivo == null || nomeArquivo.isBlank()) {
            throw new IOException("Nome de arquivo inválido.");
        }

        Path arquivo = raiz.resolve(nomeArquivo).normalize();

        if (!raiz.equals(arquivo.getParent())) {
            throw new IOException("Caminho de imagem inválido.");
        }

        return arquivo;
    }

    public Path resolverVersao(
            String nomeArquivo,
            int largura) throws IOException {

        resolverOriginal(nomeArquivo);

        if (largura != 160 && largura != 400 && largura != 800) {
            throw new IOException("Resolução inválida.");
        }

        return raiz.resolve("capas-otimizadas")
                .resolve(String.valueOf(largura))
                .resolve(nomeArquivo + ".webp");
    }

    public void excluirVersoes(String nomeArquivo) throws IOException {
        for (int largura : larguras) {
            Files.deleteIfExists(resolverVersao(nomeArquivo, largura));
        }
    }
}