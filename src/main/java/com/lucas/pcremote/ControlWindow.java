package com.lucas.pcremote;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JSeparator;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Janela de controle do app: status, endereços, celulares conectados, PIN, início com o Windows, reiniciar e sair. */
final class ControlWindow extends JFrame {

    private static final String TITLE = "Controle do PC";
    private static final Color GREEN = new Color(0x2E7D32);
    private static final Color GREEN_HEADER = new Color(0x2F8F46);
    private static final Color MUTED = new Color(0x6B6B6B);
    private static final Color DANGER = new Color(0xB3261E);
    private static final Duration CONNECTED_WINDOW = Duration.ofMinutes(2);

    private final PinStore pins;
    private final AppLifecycle lifecycle;
    private final Autostart autostart;
    private final Activity activity;
    private final int port;
    private final Path dataDir;
    private final Supplier<List<String>> urlSupplier;

    private final JLabel subtitle = new JLabel();
    private final JPanel urls = new JPanel();
    private final JLabel connected = new JLabel();
    private final JCheckBox startWithWindows = new JCheckBox("Iniciar com o Windows");
    private final Timer ticker = new Timer(1000, e -> refreshStatus());
    private boolean updating;

    ControlWindow(PinStore pins, AppLifecycle lifecycle, Autostart autostart, Activity activity, int port,
            Path dataDir) {
        this(pins, lifecycle, autostart, activity, port, dataDir, () -> NetworkInfo.urls(port));
    }

    ControlWindow(PinStore pins, AppLifecycle lifecycle, Autostart autostart, Activity activity, int port,
            Path dataDir, Supplier<List<String>> urlSupplier) {
        super(TITLE);
        this.pins = pins;
        this.lifecycle = lifecycle;
        this.autostart = autostart;
        this.activity = activity;
        this.port = port;
        this.dataDir = dataDir;
        this.urlSupplier = urlSupplier;

        setIconImage(AppIcon.create(64));
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildBody(), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);
        setContentPane(root);

        // Esc fecha o painel (o app continua na bandeja). Enter não faz nada de perigoso.
        getRootPane().registerKeyboardAction(e -> setVisible(false),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        // Só atualiza o relógio e os celulares enquanto a janela está aberta.
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                ticker.start();
            }

            @Override
            public void componentHidden(ComponentEvent e) {
                ticker.stop();
            }
        });

        setMinimumSize(new Dimension(440, 0));
        refreshStatus();
        pack();
    }

    // ---------------------------------------------------------------- ações públicas

    /** Mostra a janela na frente de tudo. */
    void open() {
        refreshUrls();
        refreshAutostart();
        refreshStatus();
        pack();
        if (!isVisible()) {
            setLocationRelativeTo(null);
        }
        setVisible(true);
        setExtendedState(NORMAL);
        setAlwaysOnTop(true); // truque para trazer para a frente no Windows
        toFront();
        setAlwaysOnTop(false);
        requestFocus();
    }

    void changePin() {
        JPasswordField first = new JPasswordField(20);
        JPasswordField second = new JPasswordField(20);
        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(left(new JLabel("Novo PIN (" + PinStore.MIN_LENGTH + " a " + PinStore.MAX_LENGTH + " caracteres):")));
        form.add(Box.createVerticalStrut(4));
        form.add(left(first));
        form.add(Box.createVerticalStrut(10));
        form.add(left(new JLabel("Repita o PIN:")));
        form.add(Box.createVerticalStrut(4));
        form.add(left(second));

        Component parent = isVisible() ? this : null;
        while (true) {
            first.requestFocusInWindow();
            int answer = JOptionPane.showConfirmDialog(parent, form, "Mudar PIN",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) {
                return;
            }
            String a = new String(first.getPassword());
            String b = new String(second.getPassword());
            if (!a.equals(b)) {
                message(parent, "Os dois PINs não são iguais.", JOptionPane.WARNING_MESSAGE);
                second.setText("");
                continue;
            }
            try {
                pins.change(a);
            } catch (RuntimeException e) {
                message(parent, e.getMessage(), JOptionPane.WARNING_MESSAGE);
                continue;
            }
            message(parent, "PIN alterado. No celular, entre de novo com o PIN novo.", JOptionPane.INFORMATION_MESSAGE);
            refreshStatus();
            return;
        }
    }

    void restart() {
        Component parent = isVisible() ? this : null;
        int answer = JOptionPane.showConfirmDialog(parent,
                "Reiniciar o controle agora?\nFica fora do ar por alguns segundos.",
                TITLE, JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer == JOptionPane.YES_OPTION) {
            runInBackground(lifecycle::restart);
        }
    }

    void quit() {
        Component parent = isVisible() ? this : null;
        int answer = JOptionPane.showConfirmDialog(parent,
                "Fechar o controle?\nO celular não consegue mais controlar o PC até você abrir o app de novo.",
                TITLE, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer == JOptionPane.YES_OPTION) {
            runInBackground(lifecycle::quit);
        }
    }

    // ---------------------------------------------------------------- montagem

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout(14, 0));
        header.setBackground(GREEN_HEADER);
        header.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        header.add(new JLabel(new ImageIcon(AppIcon.create(44))), BorderLayout.WEST);

        JLabel title = new JLabel(TITLE);
        title.setForeground(Color.WHITE);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 19f));
        subtitle.setForeground(new Color(0xE3F4E6));
        subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 12.5f));

        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.add(left(title));
        texts.add(Box.createVerticalStrut(2));
        texts.add(left(subtitle));
        header.add(texts, BorderLayout.CENTER);
        return header;
    }

    private JComponent buildBody() {
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(6, 20, 14, 20));

        body.add(section("No celular (mesmo Wi-Fi), abra"));
        urls.setLayout(new BoxLayout(urls, BoxLayout.Y_AXIS));
        urls.setOpaque(false);
        body.add(left(urls));
        JLabel tip = new JLabel("Dica: no iPhone, Compartilhar → Adicionar à Tela de Início.");
        tip.setForeground(MUTED);
        tip.setFont(tip.getFont().deriveFont(Font.PLAIN, 11.5f));
        body.add(Box.createVerticalStrut(2));
        body.add(left(tip));

        body.add(section("Conexões"));
        connected.setFont(connected.getFont().deriveFont(Font.PLAIN, 13f));
        body.add(left(connected));

        body.add(section("Ações"));
        body.add(row(button("Mudar PIN…", this::changePin),
                button("Abrir no navegador", this::openBrowser),
                button("Pasta de logs", this::openDataDir)));

        body.add(section("Sistema"));
        startWithWindows.addActionListener(e -> toggleAutostart());
        body.add(left(startWithWindows));
        return body;
    }

    private JComponent buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(new JSeparator(), BorderLayout.NORTH);

        JButton restart = button("Reiniciar", this::restart);
        JButton quit = button("Sair do app", this::quit);
        quit.setForeground(DANGER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        buttons.add(restart);
        buttons.add(quit);
        footer.add(buttons, BorderLayout.CENTER);
        return footer;
    }

    // ---------------------------------------------------------------- atualização

    private void refreshStatus() {
        String uptime = formatUptime(Duration.between(activity.startedAt(), Instant.now()));
        String pin = pins.isSet() ? "" : "  ·  ⚠ PIN não definido";
        subtitle.setText("● No ar  ·  porta " + port + "  ·  ligado há " + uptime + pin);

        List<Activity.Seen> recent = activity.recent(CONNECTED_WINDOW);
        if (!pins.isSet()) {
            connected.setForeground(DANGER);
            connected.setText("Celular bloqueado: defina um PIN em \"Mudar PIN…\".");
        } else if (recent.isEmpty()) {
            connected.setForeground(MUTED);
            connected.setText("Nenhum celular usando agora.");
        } else {
            connected.setForeground(GREEN);
            StringBuilder text = new StringBuilder("● ")
                    .append(recent.size() == 1 ? "1 celular conectado" : recent.size() + " celulares conectados")
                    .append(": ");
            for (int i = 0; i < recent.size(); i++) {
                if (i > 0) {
                    text.append(", ");
                }
                text.append(recent.get(i).ip());
            }
            text.append("  ·  último comando há ")
                    .append(formatAgo(Duration.between(recent.get(0).at(), Instant.now())));
            connected.setText(text.toString());
        }
    }

    private void refreshUrls() {
        urls.removeAll();
        List<String> list = urlSupplier.get();
        if (list.isEmpty()) {
            JLabel none = new JLabel("Nenhuma rede encontrada. Conecte o PC ao Wi-Fi.");
            none.setForeground(DANGER);
            urls.add(left(none));
        }
        for (String url : list) {
            JPanel line = new JPanel(new BorderLayout(12, 0));
            line.setOpaque(false);
            line.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
            JLabel label = new JLabel(url);
            label.setFont(new Font(Font.MONOSPACED, Font.BOLD, 15));
            line.add(label, BorderLayout.CENTER);
            JButton copy = new JButton("Copiar");
            copy.addActionListener(e -> copy(url, copy));
            line.add(copy, BorderLayout.EAST);
            line.setMaximumSize(new Dimension(Integer.MAX_VALUE, line.getPreferredSize().height));
            urls.add(left(line));
        }
        urls.revalidate();
        urls.repaint();
    }

    private void refreshAutostart() {
        updating = true;
        boolean on = autostart.enabled();
        startWithWindows.setSelected(on);
        boolean available = autostart.available();
        startWithWindows.setEnabled(available || on);
        startWithWindows.setToolTipText(available ? "Abre o controle sozinho quando o Windows liga."
                : "Só funciona quando o app roda pelo .jar (instalar.bat).");
        updating = false;
    }

    private void toggleAutostart() {
        if (updating) {
            return;
        }
        try {
            if (startWithWindows.isSelected()) {
                autostart.enable();
            } else {
                autostart.disable();
            }
        } catch (RuntimeException e) {
            message(this, e.getMessage(), JOptionPane.ERROR_MESSAGE);
            refreshAutostart();
        }
    }

    // ---------------------------------------------------------------- utilitários

    static String formatUptime(Duration d) {
        long minutes = Math.max(0, d.toMinutes());
        if (minutes < 1) {
            return "menos de 1 min";
        }
        long days = minutes / (24 * 60);
        long hours = (minutes / 60) % 24;
        long mins = minutes % 60;
        if (days > 0) {
            return days + " d " + hours + " h";
        }
        if (hours > 0) {
            return hours + " h " + mins + " min";
        }
        return mins + " min";
    }

    static String formatAgo(Duration d) {
        long seconds = Math.max(0, d.toSeconds());
        return seconds < 60 ? seconds + " s" : (seconds / 60) + " min";
    }

    private void runInBackground(Runnable action) {
        Thread t = new Thread(() -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                SwingUtilities.invokeLater(() -> message(isVisible() ? this : null, e.getMessage(),
                        JOptionPane.ERROR_MESSAGE));
            }
        }, "tray-action");
        t.start();
    }

    private void copy(String text, JButton button) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        String original = button.getText();
        button.setText("Copiado ✓");
        button.setEnabled(false);
        Timer back = new Timer(1400, e -> {
            button.setText(original);
            button.setEnabled(true);
        });
        back.setRepeats(false);
        back.start();
    }

    private void openBrowser() {
        browse(() -> Desktop.getDesktop().browse(URI.create("http://localhost:" + port)));
    }

    private void openDataDir() {
        browse(() -> Desktop.getDesktop().open(dataDir.toFile()));
    }

    private interface IoAction {
        void run() throws Exception;
    }

    private void browse(IoAction action) {
        try {
            if (!Desktop.isDesktopSupported()) {
                throw new IllegalStateException("Este sistema não permite abrir isso daqui.");
            }
            action.run();
        } catch (Exception e) {
            message(this, "Não consegui abrir: " + e.getMessage(), JOptionPane.WARNING_MESSAGE);
        }
    }

    private void message(Component parent, String text, int type) {
        JOptionPane.showMessageDialog(parent, text, TITLE, type);
    }

    private static JComponent section(String text) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(16, 0, 6, 0));
        JLabel label = new JLabel(text.toUpperCase());
        label.setForeground(MUTED);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 11f));
        p.add(label, BorderLayout.WEST);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return left(p);
    }

    private static JButton button(String text, Runnable action) {
        JButton b = new JButton(text);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> action.run());
        return b;
    }

    private static JComponent row(JButton... buttons) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        for (int i = 0; i < buttons.length; i++) {
            if (i > 0) {
                p.add(Box.createHorizontalStrut(8));
            }
            p.add(buttons[i]);
        }
        return left(p);
    }

    private static <T extends JComponent> T left(T c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }
}
