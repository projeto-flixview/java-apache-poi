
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

import java.io.InputStream;
import java.nio.file.Path;

public class LerReviews {

    public static void ler(InserirReviewJDBC jdbc, Path arquivo) {

        ZipSecureFile.setMaxEntrySize(200L * 1024 * 1024);
        ZipSecureFile.setMaxFileCount(20000);

        try (OPCPackage pacote = OPCPackage.open(arquivo.toFile())) {

            XSSFReader leitor = new XSSFReader(pacote);
            ReadOnlySharedStringsTable strings = new ReadOnlySharedStringsTable(pacote);

            XSSFReader.SheetIterator planilhas = (XSSFReader.SheetIterator) leitor.getSheetsData();

            while (planilhas.hasNext()) {

                try (InputStream planilha = planilhas.next()) {

                    String nomePlanilha = planilhas.getSheetName();

                    Integer idTitulo = extrairIdTitulo(nomePlanilha);

                    if (idTitulo == null) {
                        continue;
                    }

                    if (!jdbc.tituloExiste(idTitulo)) {
                        continue;
                    }

                    XMLReader leitorXml = XMLHelper.newXMLReader();

                    XSSFSheetXMLHandler.SheetContentsHandler dados = new XSSFSheetXMLHandler.SheetContentsHandler() {

                        String[] celulas = new String[3];

                        public void startRow(int numeroLinha) {
                            celulas = new String[3];
                        }

                        public void cell(String referencia, String valor, org.apache.poi.xssf.usermodel.XSSFComment comentario) {
                            int coluna = new CellReference(referencia).getCol();

                            if (coluna < celulas.length) {
                                celulas[coluna] = valor;
                            }
                        }

                        public void endRow(int numeroLinha) {

                            if (numeroLinha == 0) {
                                return;
                            }
                            String author = celulas[0];
                            String content = celulas[1];
                            String rating = celulas[2];

                            if ((author == null || author.isBlank()) && (content == null || content.isBlank()) && (rating == null || rating.isBlank())) {
                                return;
                            }

                            jdbc.inserir(author, content, rating, idTitulo);
                        }
                    };
                    leitorXml.setContentHandler(new XSSFSheetXMLHandler(null, strings, dados, new DataFormatter(), false));
                    leitorXml.parse(new InputSource(planilha));
                }
            }
            System.out.println();

        } catch (Exception e) {
            Main.logErro("LerReviews", 2, "[ERRO] Falha ao ler a planilha: " + e.getMessage());
            throw new RuntimeException(Main.getDataHora() + "[ERRO] Falha durante a leitura das reviews.", e);
        }
    }

    private static Integer extrairIdTitulo(String nomePlanilha) {

        try {
            if (nomePlanilha.startsWith("m_")) {
                return Integer.valueOf(nomePlanilha.substring(2));
            }
            if (nomePlanilha.startsWith("tv_")) {
                return Integer.valueOf(nomePlanilha.substring(3));
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return null;
    }
}
