import java.awt.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;

import unbbayes.gui.SvgIcons;
import unbbayes.gui.Theme;

/**
 * Pictures of "Open example" on Core 4.x (#2905), in today's look. Never shipped.
 * Arguments: output folder, folder of the example networks, optional filter.
 */
public final class OpenExampleMockups {
	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	public static void main(String[] a) throws Exception {
		CoreMockups.nets = new File(a[1]);
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			s.put("1-nothing-open", () -> app(startArea(), null));
			s.put("2-open-example", () -> app(startArea(), dialog(true)));
			s.put("3-none-installed", () -> app(new JPanel(), dialog(false)));
			s.forEach((k, v) -> DesignKit.paint(v.get(), 1100, 680, new File(a[0], k + ".png")));
		});
		System.exit(0);
	}

	static JComponent app(JComponent start, JComponent dialog) {
		JMenuBar bar = new JMenuBar();
		for (String s : new String[] { t("File", "Arquivo"), t("Edit", "Editar"), t("View", "Exibir"), t("Window", "Janela"), "Plugins", t("Help", "Ajuda") }) {
			bar.add(new JMenu(s));
		}
		List<JComponent> c = new ArrayList<>();
		for (String s : "file-plus | folder-open save | sun moon monitor | layers-2 rows-2 columns-2 | circle-question-mark".split(" ")) {
			c.add(s.equals("|") ? DesignKit.bar() : new JLabel(SvgIcons.lucide(s)));
		}
		c.add(DesignKit.push());
		JPanel top = new JPanel(new BorderLayout());
		top.add(bar, BorderLayout.NORTH);
		top.add(DesignKit.pad(DesignKit.row(14, c.toArray(new JComponent[0])), 10, 14, 10, 14));
		JPanel desk = new JPanel(new GridBagLayout());
		desk.setBackground(UIManager.getColor("Desktop.background"));
		start.setOpaque(false);
		desk.add(start);
		JPanel x = new JPanel(new BorderLayout());
		x.add(top, BorderLayout.NORTH);
		x.add(desk);
		if (dialog == null) {
			return x;
		}
		JPanel over = DesignKit.panel(new GridBagLayout());
		over.add(dialog);
		JPanel all = new JPanel(null) {
			@Override
			public boolean isOptimizedDrawingEnabled() {
				return false;
			}

			@Override
			public void doLayout() {
				for (Component k : getComponents()) {
					k.setBounds(0, 0, getWidth(), getHeight());
				}
			}
		};
		all.add(over);
		all.add(x);
		return all;
	}

	static JComponent startArea() {
		JPanel p = new DesignKit.Rounded(DesignKit.panel(), DesignKit.p.nodeBorder(), 10);
		p.setLayout(new BorderLayout());
		JComponent left = DesignKit.column(DesignKit.section(t("Start", "Começar")), DesignKit.gap(12), DesignKit.row(0, wide(DesignKit.primary(t("New Bayesian network", "Nova rede bayesiana")))), DesignKit.gap(8), DesignKit.row(0, wide(DesignKit.button(t("Open…", "Abrir…")))));
		JComponent right = DesignKit.column(DesignKit.section(t("Try an example", "Experimente um exemplo")), DesignKit.gap(8), example(t("Chest clinic", "Clínica torácica"), t("Is it cancer, tuberculosis or bronchitis?", "É câncer, tuberculose ou bronquite?"), false),
				example(t("Oil wildcatter", "Prospecção de petróleo"), t("Pay for a test before drilling?", "Pagar por um teste antes de perfurar?"), false), example(t("Car buyer", "Compra de carro"), t("Which tests are worth their price?", "Quais testes valem o preço?"), false), DesignKit.gap(8),
				DesignKit.row(0, DesignKit.link(t("All examples…", "Todos os exemplos…")), DesignKit.push()));
		p.add(DesignKit.fixed(DesignKit.pad(left, 22, 24, 22, 24), 250), BorderLayout.WEST);
		p.add(DesignKit.fixed(DesignKit.edge(wrap(DesignKit.pad(right, 22, 22, 20, 22)), 0, 1, 0, 0), 400));
		return p;
	}

	static JComponent wrap(JComponent c) {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(c);
		return x;
	}

	static JComponent wide(JButton b) {
		b.setMaximumSize(new Dimension(1000, b.getPreferredSize().height));
		b.setPreferredSize(new Dimension(200, b.getPreferredSize().height));
		return b;
	}

	static JComponent example(String name, String line, boolean sel) {
		JPanel x = new DesignKit.Rounded(sel ? DesignKit.p.selectionFill() : null, null, 7);
		x.setLayout(new BorderLayout(12, 0));
		JPanel q = DesignKit.panel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.weightx = 1;
		c.anchor = GridBagConstraints.WEST;
		c.gridx = 0;
		q.add(DesignKit.strong(name), c);
		c.insets = new Insets(3, 0, 0, 0);
		q.add(DesignKit.caption(line), c);
		x.add(q);
		return DesignKit.wide(DesignKit.pad(x, 6, 0, 6, 0));
	}

	static JComponent group(String s) {
		return DesignKit.pad(DesignKit.row(0, DesignKit.text(s, Font.BOLD, 11.5f, DesignKit.p.mutedText()), DesignKit.push()), 8, 8, 3, 8);
	}

	static JComponent dialog(boolean some) {
		JPanel d = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		d.setLayout(new BorderLayout());
		JLabel title = DesignKit.text(t("Open Example", "Abrir exemplo"), Font.BOLD, 13.5f, DesignKit.p.text());
		title.setHorizontalAlignment(SwingConstants.CENTER);
		d.add(DesignKit.edge(wrap(DesignKit.pad(title, 9, 0, 9, 0)), 0, 0, 1, 0), BorderLayout.NORTH);
		JButton open = DesignKit.primary(some ? t("Open", "Abrir") : t("Open from Gallery…", "Abrir da galeria…"));
		JComponent foot = some ? DesignKit.row(8, DesignKit.caption(t("Opens as a copy. Save asks where to keep it.", "Abre como cópia. Ao salvar, você escolhe onde guardar.")), DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), open)
				: DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), open);
		d.add(DesignKit.pad(foot, 12, 16, 14, 16), BorderLayout.SOUTH);
		if (!some) {
			d.add(DesignKit.pad(DesignKit.column(DesignKit.strong(t("No examples are installed", "Nenhum exemplo instalado")), DesignKit.gap(6), DesignKit.wrapped(t("This copy of UnBBayes came without its examples folder. The gallery has models you can download.", "Esta cópia do UnBBayes veio sem a pasta de exemplos. A galeria tem modelos para baixar."), 270, 13f, DesignKit.p.text())), 22, 24, 14, 24));
			return DesignKit.pref(d, 430, 212);
		}
		JComponent list = DesignKit.column(DesignKit.search(t("Search examples…", "Buscar exemplos…")), group(t("Bayesian networks and decisions", "Redes bayesianas e decisões")), row(t("Alarm", "Alarm"), false), row(t("Car buyer", "Compra de carro"), false), row(t("Chest clinic", "Clínica torácica"), true), row(t("Oil wildcatter", "Prospecção de petróleo"), false), row("Pathfinder", false),
				group("MEBN"), row("StarTrek", false), row(t("Vehicle identification", "Identificação de veículos"), false), group("Noisy-MAX"), row(t("Fever", "Febre"), false), group("OOBN"), row("StarTrek", false));
		JPanel l = DesignKit.panel(new BorderLayout());
		l.add(list, BorderLayout.NORTH);
		d.add(DesignKit.fixed(DesignKit.pad(l, 14, 14, 8, 12), 270), BorderLayout.WEST);
		JPanel r = DesignKit.panel(new BorderLayout(0, 14));
		r.add(new CoreMockups.Mini(new File(CoreMockups.nets, "asia.net")));
		r.add(DesignKit.column(DesignKit.section(t("Chest clinic", "Clínica torácica")), DesignKit.gap(4), DesignKit.wrapped(t("Is it cancer, tuberculosis or bronchitis? A small network to start with.", "É câncer, tuberculose ou bronquite? Uma rede pequena para começar."), 270, 13f, DesignKit.p.text()), DesignKit.gap(8), DesignKit.caption(t("Bayesian network · 8 nodes · asia.net", "Rede bayesiana · 8 nós · asia.net"))), BorderLayout.SOUTH);
		d.add(DesignKit.edge(wrap(DesignKit.pad(r, 14, 16, 10, 16)), 0, 1, 1, 0));
		return DesignKit.pref(d, 700, 500);
	}

	static JComponent row(String s, boolean on) {
		return DesignKit.item(0, null, s, null, on);
	}
}
