package com.lucas.pcremote;

import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.TrayIcon.MessageType;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

/**
 * Ícone na bandeja do Windows (perto do relógio). Duplo clique abre a janela de controle;
 * botão direito abre o menu. Só liga quando o app é iniciado pelo main (remote.tray=true),
 * então os testes não abrem ícone nenhum.
 */
@Component
@ConditionalOnProperty(name = "remote.tray", havingValue = "true")
class TrayApp implements ApplicationListener<ApplicationReadyEvent>, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(TrayApp.class);
    private static final String TITLE = "Controle do PC";

    private final PinStore pins;
    private final AppLifecycle lifecycle;
    private final Autostart autostart;
    private final AppSettings settings;
    private final Activity activity;
    private final int port;

    private volatile TrayIcon icon;

    TrayApp(PinStore pins, AppLifecycle lifecycle, Autostart autostart, AppSettings settings,
            Activity activity, @Value("${server.port}") int port) {
        this.pins = pins;
        this.lifecycle = lifecycle;
        this.autostart = autostart;
        this.settings = settings;
        this.activity = activity;
        this.port = port;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        SwingUtilities.invokeLater(this::install);
    }

    private void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // fica com o visual padrão do Java
        }
        if (!SystemTray.isSupported()) {
            log.warn("Este sistema não tem bandeja. O controle funciona, mas sem ícone.");
            return;
        }

        boolean firstRun = enableAutostartOnFirstRun();

        ControlWindow window = new ControlWindow(pins, lifecycle, autostart, activity, port, settings.dir());

        PopupMenu menu = new PopupMenu();
        menu.add(item("Abrir painel", window::open));
        menu.add(item("Mudar PIN…", window::changePin));
        menu.addSeparator();
        menu.add(item("Reiniciar", window::restart));
        menu.add(item("Sair", window::quit));

        TrayIcon trayIcon = new TrayIcon(AppIcon.create(32), TITLE + " (porta " + port + ")", menu);
        trayIcon.setImageAutoSize(true);
        trayIcon.addActionListener(e -> window.open()); // duplo clique
        try {
            SystemTray.getSystemTray().add(trayIcon);
        } catch (Exception e) {
            log.error("Não consegui criar o ícone da bandeja", e);
            return;
        }
        icon = trayIcon;

        if (!pins.isSet()) {
            JOptionPane.showMessageDialog(null,
                    "Falta definir o PIN. Enquanto isso o celular fica bloqueado.",
                    TITLE, JOptionPane.INFORMATION_MESSAGE);
            window.open();
            window.changePin();
        } else if (firstRun) {
            trayIcon.displayMessage(TITLE, "Rodando. Duplo clique no ícone abre o painel. "
                    + "Vai iniciar junto com o Windows (dá para desligar no painel).", MessageType.INFO);
        }
    }

    /** Na primeira execução pelo .jar liga o início com o Windows (o painel permite desligar). */
    private boolean enableAutostartOnFirstRun() {
        if (settings.get("autostart.asked") != null || !autostart.available()) {
            return false;
        }
        try {
            autostart.enable();
            settings.put("autostart.asked", "true");
            return true;
        } catch (RuntimeException e) {
            log.warn("Não consegui ligar o início com o Windows: {}", e.getMessage());
            return false;
        }
    }

    private static MenuItem item(String label, Runnable action) {
        MenuItem item = new MenuItem(label);
        item.addActionListener(e -> action.run());
        return item;
    }

    @Override
    public void destroy() {
        TrayIcon current = icon;
        if (current != null && SystemTray.isSupported()) {
            SystemTray.getSystemTray().remove(current); // evita ícone "fantasma" na bandeja
        }
    }
}
