
package school.sptech;

import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.xssf.eventusermodel.ReadOnlySharedStringsTable;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.apache.poi.xssf.eventusermodel.XSSFSheetXMLHandler;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.XMLHelper;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static school.sptech.Titulos.converterDouble;

public class LerFilmes {

    public static void ler(InserirTituloJDBC jdbc) throws IOException {

        ZipSecureFile.setMaxEntrySize(200L * 1024 * 1024);

        Path arquivo = Files.createTempFile("flixview-", ".xlsx");

        try {
            try (S3Client s3 = new S3Provider().getS3Client()) {
                Files.delete(arquivo);
                s3.getObject(
                        GetObjectRequest.builder()
                                .bucket("s3-flixview-bd")
                                .key("flixview_catalogo_completo.xlsx")
                                .build(),
                        ResponseTransformer.toFile(arquivo)
                );

                try (OPCPackage pacote = OPCPackage.open(arquivo.toFile())) {

                    XSSFReader leitor = new XSSFReader(pacote);
                    ReadOnlySharedStringsTable strings = new ReadOnlySharedStringsTable(pacote);

                    XMLReader leitorXml = XMLHelper.newXMLReader();

                    XSSFSheetXMLHandler.SheetContentsHandler dados =
                            new XSSFSheetXMLHandler.SheetContentsHandler() {

                                String[] celulas = new String[29];

                                public void startRow(int numeroLinha) {
                                    celulas = new String[29];
                                }

                                public void cell(String referencia, String valor,
                                                 org.apache.poi.xssf.usermodel.XSSFComment comentario) {

                                    int coluna = new CellReference(referencia).getCol();

                                    if (coluna < celulas.length) {
                                        celulas[coluna] = valor;
                                    }
                                }

                                public void endRow(int numeroLinha) {

                                    if (numeroLinha == 0) {
                                        return;
                                    }

                                    if (numeroLinha > 10) {
                                        return;
                                    } // tirar depois do teste

                                    Titulos filme = new Filme(
                                            Integer.valueOf(celulas[0]), celulas[1], celulas[2],
                                            celulas[3], celulas[4], celulas[5],
                                            converterDouble(celulas[7]), Integer.valueOf(celulas[8]),
                                            converterDouble(celulas[9]), celulas[10], celulas[14],
                                            celulas[19], celulas[20], celulas[21], celulas[26],
                                            celulas[11], celulas[15]
                                    );

                                    jdbc.inserir(filme);
                                }
                            };

                    leitorXml.setContentHandler(
                            new XSSFSheetXMLHandler(null, strings, dados, new DataFormatter(), false)
                    );

                    try (InputStream planilha = leitor.getSheetsData().next()) {
                        leitorXml.parse(new InputSource(planilha));
                    }
                }
            }

        } catch (Exception e) {
            Main.logErro("LerFilmes", 2,
                    "[ERRO] Falha ao ler a planilha: " + e.getMessage());

            throw new RuntimeException(
                    Main.getDataHora() + "[ERRO] Erro durante a leitura do catálogo.", e
            );

        } finally {
            Files.deleteIfExists(arquivo);
        }
    }
}
