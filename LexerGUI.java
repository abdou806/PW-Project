import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.regex.*;

public class LexerGUI extends JFrame {

    // ====== Analyseur lexical (mêmes règles que scanner.l) ======
    private static final Set<String> KEYWORDS =
            new HashSet<>(Arrays.asList("if", "else", "while", "int", "float"));

    private static final String[] TYPES = {
        "COMMENT", "NUMALPHA", "NUMBER", "WORD", "OPERATOR",
        "ASSIGNMENT", "SEPARATOR", "SPACE", "TAB", "CARRIAGE_RETURN",
        "NEWLINE", "INVALID"
    };

    private static final Pattern[] PATTERNS = {
        Pattern.compile("//[^\\n]*"),
        Pattern.compile("[0-9]+[A-Za-z_][0-9A-Za-z_]*"),
        Pattern.compile("[0-9]+(\\.[0-9]+)?"),
        Pattern.compile("[A-Za-z_][A-Za-z0-9_]*"),
        Pattern.compile("==|!=|<=|>=|[+\\-*/<>]"),
        Pattern.compile("="),
        Pattern.compile("[;,(){}]"),
        Pattern.compile(" "),
        Pattern.compile("\\t"),
        Pattern.compile("\\r"),
        Pattern.compile("\\n"),
        Pattern.compile(".", Pattern.DOTALL)
    };

    // Chaque token = {ligne (Integer), type (String), lexème (String)}
    static List<Object[]> analyze(String src) {
        List<Object[]> tokens = new ArrayList<>();
        int pos = 0, line = 1;
        while (pos < src.length()) {
            int bestLen = 0, bestIdx = -1;
            for (int i = 0; i < PATTERNS.length; i++) {
                Matcher m = PATTERNS[i].matcher(src);
                m.region(pos, src.length());
                if (m.lookingAt() && m.end() - pos > bestLen) {
                    bestLen = m.end() - pos;
                    bestIdx = i;
                }
            }
            String lexeme = src.substring(pos, pos + bestLen);
            String type = TYPES[bestIdx];
            if (type.equals("WORD"))
                type = KEYWORDS.contains(lexeme) ? "KEYWORD" : "IDENTIFIER";
            tokens.add(new Object[]{line, type, lexeme});
            if (type.equals("NEWLINE")) line++;
            pos += bestLen;
        }
        return tokens;
    }

    private static Color colorFor(String type) {
        switch (type) {
            case "KEYWORD":    return new Color(220, 235, 255);
            case "IDENTIFIER": return new Color(230, 255, 230);
            case "NUMBER":
            case "NUMALPHA":   return new Color(255, 245, 205);
            case "OPERATOR":
            case "ASSIGNMENT": return new Color(245, 225, 255);
            case "COMMENT":    return new Color(235, 235, 235);
            case "INVALID":    return new Color(255, 215, 215);
            default:           return Color.WHITE;
        }
    }

    // ====== Interface ======
    private final JTextArea input = new JTextArea();
    private final DefaultTableModel model =
            new DefaultTableModel(new String[]{"Ligne", "Type", "Lexème"}, 0);
    private final JTable table;
    private final JLabel status = new JLabel(" ");
    private final JCheckBox showSpaces = new JCheckBox("Afficher les espaces/tabs/sauts de ligne", true);

    public LexerGUI() {
        super("Analyseur lexical");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 600);
        setLocationRelativeTo(null);

        table = new JTable(model) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
            @Override public Component prepareRenderer(TableCellRenderer rr, int row, int col) {
                Component c = super.prepareRenderer(rr, row, col);
                if (!isRowSelected(row)) {
                    c.setBackground(colorFor(String.valueOf(getValueAt(row, 1))));
                    c.setForeground(Color.BLACK);
                }
                return c;
            }
        };

        input.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        input.setTabSize(4);
        table.setRowHeight(22);
        table.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        table.getColumnModel().getColumn(0).setMaxWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(150);

        JButton openBtn = new JButton("Ouvrir un fichier...");
        JButton runBtn = new JButton("Analyser");
        JButton clearBtn = new JButton("Effacer");
        openBtn.addActionListener(e -> openFile());
        runBtn.addActionListener(e -> run());
        clearBtn.addActionListener(e -> { input.setText(""); model.setRowCount(0); status.setText(" "); });

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(openBtn);
        top.add(runBtn);
        top.add(clearBtn);
        top.add(showSpaces);

        JPanel left = new JPanel(new BorderLayout());
        left.setBorder(BorderFactory.createTitledBorder("Code source"));
        left.add(new JScrollPane(input), BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout());
        right.setBorder(BorderFactory.createTitledBorder("Tokens"));
        right.add(new JScrollPane(table), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.45);

        add(top, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        status.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
    }

    private void openFile() {
        JFileChooser fc = new JFileChooser(new File("."));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                byte[] bytes = Files.readAllBytes(fc.getSelectedFile().toPath());
                input.setText(new String(bytes, StandardCharsets.UTF_8));
                input.setCaretPosition(0);
                run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Erreur de lecture : " + ex.getMessage(),
                        "Erreur", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void run() {
        model.setRowCount(0);
        List<Object[]> tokens = analyze(input.getText());
        int shown = 0, invalid = 0;
        for (Object[] t : tokens) {
            String type = (String) t[1];
            String text = (String) t[2];
            if (type.equals("INVALID")) invalid++;
            boolean blank = type.equals("SPACE") || type.equals("TAB")
                    || type.equals("NEWLINE") || type.equals("CARRIAGE_RETURN");
            if (blank && !showSpaces.isSelected()) continue;
            String shownText = text
                    .replace(" ", "\u2423")
                    .replace("\t", "\\t")
                    .replace("\r", "\\r")
                    .replace("\n", "\\n");
            model.addRow(new Object[]{t[0], type, shownText});
            shown++;
        }
        status.setText("Tokens : " + tokens.size() + "   |   Affichés : " + shown
                + "   |   Invalides : " + invalid);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LexerGUI().setVisible(true));
    }
}