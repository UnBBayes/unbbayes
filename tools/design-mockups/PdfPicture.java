import java.awt.*;
import java.awt.font.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.awt.image.renderable.RenderableImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.AttributedCharacterIterator;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.*;

/**
 * Writes what is painted on it as a PDF of one page, without a library: every shape, line and letter becomes a path, so it stays sharp at any
 * size and needs no font. Enough for drawings made of filled and drawn shapes and words; pictures, clips and transparency are left out.
 */
final class PdfPicture extends Graphics2D {
	private static final FontRenderContext WORDS = new FontRenderContext(null, true, true);

	private final StringBuilder page;
	private final AffineTransform at;
	private Color color = Color.BLACK;
	private Stroke stroke = new BasicStroke();
	private Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

	private PdfPicture(StringBuilder page, AffineTransform at) {
		this.page = page;
		this.at = at;
	}

	/** @param wide how wide the picture is on paper, in points; one point is 1/72 inch */
	static void write(File file, double width, double height, double wide, Consumer<Graphics2D> drawing) throws IOException {
		double k = wide / width, high = height * k;
		StringBuilder page = new StringBuilder();
		drawing.accept(new PdfPicture(page, new AffineTransform(k, 0, 0, -k, 0, high))); // PDF counts from the bottom
		ByteArrayOutputStream packed = new ByteArrayOutputStream();
		try (DeflaterOutputStream d = new DeflaterOutputStream(packed)) {
			d.write(page.toString().getBytes(StandardCharsets.US_ASCII));
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		java.util.List<Integer> places = new ArrayList<>();
		add(out, "%PDF-1.4\n");
		String[] parts = { "<</Type/Catalog/Pages 2 0 R>>", "<</Type/Pages/Kids[3 0 R]/Count 1>>",
				String.format(Locale.ROOT, "<</Type/Page/Parent 2 0 R/MediaBox[0 0 %.2f %.2f]/Resources<<>>/Contents 4 0 R>>", wide, high), "<</Length " + packed.size() + "/Filter/FlateDecode>>" };
		for (int i = 0; i < parts.length; i++) {
			places.add(out.size());
			add(out, (i + 1) + " 0 obj\n" + parts[i] + "\n");
			if (i == 3) {
				add(out, "stream\n");
				out.write(packed.toByteArray());
				add(out, "\nendstream\n");
			}
			add(out, "endobj\n");
		}
		int table = out.size();
		add(out, "xref\n0 5\n0000000000 65535 f \n");
		for (int p : places) {
			add(out, String.format("%010d 00000 n \n", p));
		}
		add(out, "trailer\n<</Size 5/Root 1 0 R>>\nstartxref\n" + table + "\n%%EOF\n");
		try (OutputStream o = new FileOutputStream(file)) {
			out.writeTo(o);
		}
	}

	private static void add(ByteArrayOutputStream out, String s) throws IOException {
		out.write(s.getBytes(StandardCharsets.US_ASCII));
	}

	@Override
	public void fill(Shape s) {
		page.append(String.format(Locale.ROOT, "%.3f %.3f %.3f rg\n", color.getRed() / 255.0, color.getGreen() / 255.0, color.getBlue() / 255.0));
		PathIterator i = s.getPathIterator(at);
		double[] c = new double[6];
		double x = 0, y = 0;
		boolean any = false;
		for (; !i.isDone(); i.next()) {
			any = true;
			switch (i.currentSegment(c)) {
			case PathIterator.SEG_MOVETO -> path("m", x = c[0], y = c[1]);
			case PathIterator.SEG_LINETO -> path("l", x = c[0], y = c[1]);
			case PathIterator.SEG_QUADTO -> { // PDF has only cubic curves
				path("c", x + (c[0] - x) * 2 / 3, y + (c[1] - y) * 2 / 3, c[2] + (c[0] - c[2]) * 2 / 3, c[3] + (c[1] - c[3]) * 2 / 3, c[2], c[3]);
				x = c[2];
				y = c[3];
			}
			case PathIterator.SEG_CUBICTO -> path("c", c[0], c[1], c[2], c[3], x = c[4], y = c[5]);
			default -> page.append("h\n");
			}
		}
		if (any) {
			page.append(i.getWindingRule() == PathIterator.WIND_EVEN_ODD ? "f*\n" : "f\n");
		}
	}

	private void path(String what, double... c) {
		for (double v : c) {
			page.append(String.format(Locale.ROOT, "%.2f ", v));
		}
		page.append(what).append('\n');
	}

	@Override
	public void draw(Shape s) {
		fill(stroke.createStrokedShape(s));
	}

	@Override
	public void drawString(String s, float x, float y) {
		if (!s.isEmpty()) {
			fill(new TextLayout(s, font, WORDS).getOutline(AffineTransform.getTranslateInstance(x, y)));
		}
	}

	@Override
	public void drawString(String s, int x, int y) {
		drawString(s, (float) x, (float) y);
	}

	@Override
	public Graphics create() {
		PdfPicture g = new PdfPicture(page, new AffineTransform(at));
		g.color = color;
		g.stroke = stroke;
		g.font = font;
		return g;
	}

	@Override
	public void transform(AffineTransform t) {
		at.concatenate(t);
	}

	@Override
	public void translate(double x, double y) {
		at.translate(x, y);
	}

	@Override
	public void translate(int x, int y) {
		at.translate(x, y);
	}

	@Override
	public void scale(double x, double y) {
		at.scale(x, y);
	}

	@Override
	public void rotate(double a) {
		at.rotate(a);
	}

	@Override
	public void rotate(double a, double x, double y) {
		at.rotate(a, x, y);
	}

	@Override
	public void shear(double x, double y) {
		at.shear(x, y);
	}

	@Override
	public void setTransform(AffineTransform t) {
		at.setTransform(t);
	}

	@Override
	public AffineTransform getTransform() {
		return new AffineTransform(at);
	}

	@Override
	public void setColor(Color c) {
		color = c == null ? color : c;
	}

	@Override
	public Color getColor() {
		return color;
	}

	@Override
	public void setPaint(Paint p) {
		if (p instanceof Color) {
			setColor((Color) p);
		} else if (p != null) {
			throw new UnsupportedOperationException("only plain colours");
		}
	}

	@Override
	public Paint getPaint() {
		return color;
	}

	@Override
	public void setStroke(Stroke s) {
		stroke = s;
	}

	@Override
	public Stroke getStroke() {
		return stroke;
	}

	@Override
	public void setFont(Font f) {
		font = f == null ? font : f;
	}

	@Override
	public Font getFont() {
		return font;
	}

	@Override
	public FontMetrics getFontMetrics(Font f) {
		return new Canvas().getFontMetrics(f);
	}

	@Override
	public FontRenderContext getFontRenderContext() {
		return WORDS;
	}

	@Override
	public void drawGlyphVector(GlyphVector g, float x, float y) {
		fill(g.getOutline(x, y));
	}

	@Override
	public void drawLine(int a, int b, int c, int d) {
		draw(new Line2D.Double(a, b, c, d));
	}

	@Override
	public void fillRect(int x, int y, int w, int h) {
		fill(new Rectangle(x, y, w, h));
	}

	@Override
	public void drawRoundRect(int x, int y, int w, int h, int a, int b) {
		draw(new RoundRectangle2D.Double(x, y, w, h, a, b));
	}

	@Override
	public void fillRoundRect(int x, int y, int w, int h, int a, int b) {
		fill(new RoundRectangle2D.Double(x, y, w, h, a, b));
	}

	@Override
	public void drawOval(int x, int y, int w, int h) {
		draw(new Ellipse2D.Double(x, y, w, h));
	}

	@Override
	public void fillOval(int x, int y, int w, int h) {
		fill(new Ellipse2D.Double(x, y, w, h));
	}

	@Override
	public void drawArc(int x, int y, int w, int h, int s, int a) {
		draw(new Arc2D.Double(x, y, w, h, s, a, Arc2D.OPEN));
	}

	@Override
	public void fillArc(int x, int y, int w, int h, int s, int a) {
		fill(new Arc2D.Double(x, y, w, h, s, a, Arc2D.PIE));
	}

	@Override
	public void drawPolyline(int[] x, int[] y, int n) {
		for (int i = 1; i < n; i++) {
			drawLine(x[i - 1], y[i - 1], x[i], y[i]);
		}
	}

	@Override
	public void drawPolygon(int[] x, int[] y, int n) {
		draw(new Polygon(x, y, n));
	}

	@Override
	public void fillPolygon(int[] x, int[] y, int n) {
		fill(new Polygon(x, y, n));
	}

	// ---- what such a drawing doesn't use ----

	private static UnsupportedOperationException none() {
		return new UnsupportedOperationException("not for a drawing of shapes and words");
	}

	@Override
	public void drawString(AttributedCharacterIterator i, int x, int y) {
		throw none();
	}

	@Override
	public void drawString(AttributedCharacterIterator i, float x, float y) {
		throw none();
	}

	@Override
	public boolean drawImage(Image i, AffineTransform t, ImageObserver o) {
		throw none();
	}

	@Override
	public void drawImage(BufferedImage i, BufferedImageOp o, int x, int y) {
		throw none();
	}

	@Override
	public void drawRenderedImage(RenderedImage i, AffineTransform t) {
		throw none();
	}

	@Override
	public void drawRenderableImage(RenderableImage i, AffineTransform t) {
		throw none();
	}

	@Override
	public boolean drawImage(Image i, int x, int y, ImageObserver o) {
		throw none();
	}

	@Override
	public boolean drawImage(Image i, int x, int y, int w, int h, ImageObserver o) {
		throw none();
	}

	@Override
	public boolean drawImage(Image i, int x, int y, Color c, ImageObserver o) {
		throw none();
	}

	@Override
	public boolean drawImage(Image i, int x, int y, int w, int h, Color c, ImageObserver o) {
		throw none();
	}

	@Override
	public boolean drawImage(Image i, int a, int b, int c, int d, int e, int f, int g, int h, ImageObserver o) {
		throw none();
	}

	@Override
	public boolean drawImage(Image i, int a, int b, int c, int d, int e, int f, int g, int h, Color k, ImageObserver o) {
		throw none();
	}

	@Override
	public void copyArea(int x, int y, int w, int h, int a, int b) {
		throw none();
	}

	@Override
	public void setXORMode(Color c) {
		throw none();
	}

	@Override
	public void setPaintMode() {
	}

	@Override
	public void clearRect(int x, int y, int w, int h) {
		throw none();
	}

	@Override
	public Rectangle getClipBounds() {
		return null;
	}

	@Override
	public void clipRect(int x, int y, int w, int h) {
	}

	@Override
	public void setClip(int x, int y, int w, int h) {
	}

	@Override
	public Shape getClip() {
		return null;
	}

	@Override
	public void setClip(Shape s) {
	}

	@Override
	public void clip(Shape s) {
	}

	@Override
	public boolean hit(Rectangle r, Shape s, boolean on) {
		return false;
	}

	@Override
	public GraphicsConfiguration getDeviceConfiguration() {
		return null;
	}

	@Override
	public void setComposite(Composite c) {
	}

	@Override
	public Composite getComposite() {
		return AlphaComposite.SrcOver;
	}

	@Override
	public void setBackground(Color c) {
	}

	@Override
	public Color getBackground() {
		return Color.WHITE;
	}

	@Override
	public void setRenderingHint(RenderingHints.Key k, Object v) {
	}

	@Override
	public Object getRenderingHint(RenderingHints.Key k) {
		return null;
	}

	@Override
	public void setRenderingHints(Map<?, ?> h) {
	}

	@Override
	public void addRenderingHints(Map<?, ?> h) {
	}

	@Override
	public RenderingHints getRenderingHints() {
		return new RenderingHints(null);
	}

	@Override
	public void dispose() {
	}
}
