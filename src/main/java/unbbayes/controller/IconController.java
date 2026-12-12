package unbbayes.controller;

import java.awt.image.BufferedImage;
import java.io.Serializable;

import javax.swing.ImageIcon;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.gui.SvgIcons;

/**
 * Controller the icons. 
 * 
 * @author Mário Henrique Paes Vieira (mariohpv@bol.com.br)
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @version 2.0 13/04/2008
 */

public class IconController implements Serializable {

	private static final long serialVersionUID = 1L;

	private static IconController singleton;
	
	protected ImageIcon unbbayesIcon;
	
	protected ImageIcon homeIcon;

	protected ImageIcon metalIcon;

	protected ImageIcon motifIcon;

	protected ImageIcon windowsIcon;

	protected ImageIcon cascadeIcon;

	protected ImageIcon tileIcon;

	protected ImageIcon helpIcon;

	protected ImageIcon globalOptionIcon;

	protected ImageIcon printIcon;

	protected ImageIcon visualizeIcon;

	protected ImageIcon openIcon;

	protected ImageIcon evaluateIcon;
	
	protected ImageIcon compileIcon;

	protected ImageIcon saveIcon;

	protected ImageIcon returnIcon;

	protected ImageIcon openMetaphorIcon;

	protected ImageIcon saveMetaphorIcon;

	protected ImageIcon diagnosticMetaphorIcon;

	protected ImageIcon openMetaphorRollOverIcon;

	protected ImageIcon saveMetaphorRollOverIcon;

	protected ImageIcon diagnosticMetaphorRollOverIcon;

	protected ImageIcon yesStateIcon;

	protected ImageIcon noStateIcon;

	protected ImageIcon emptyStateIcon;

	protected ImageIcon moreIcon;

	protected ImageIcon lessIcon;

	protected ImageIcon folderSmallIcon;

	protected ImageIcon colapseIcon;

	protected ImageIcon expandIcon;

	protected ImageIcon propagateIcon;

	protected ImageIcon printTableIcon;

	protected ImageIcon printPreviewTableIcon;

	protected ImageIcon edgeIcon;

	protected ImageIcon printNetIcon;

	protected ImageIcon printPreviewNetIcon;

	protected ImageIcon saveNetIcon;

	protected ImageIcon folderSmallDisabledIcon;

	protected ImageIcon yellowBallIcon;

	protected ImageIcon greenBallIcon;
	
	protected ImageIcon grayBorderIcon; 
	
	protected ImageIcon grayBoxIcon; 	

	protected ImageIcon arffFileIcon = new ImageIcon(getClass().getResource(
			"/icons/arff-file.gif"));

	protected ImageIcon txtFileIcon = new ImageIcon(getClass().getResource(
			"/icons/txt-file.gif"));

	protected ImageIcon netFileIcon = new ImageIcon(getClass().getResource(
			"/icons/net-file.gif"));

	protected ImageIcon deleteFolderIcon;

	protected ImageIcon renameFolderIcon;

	protected ImageIcon addFolderIcon;

	protected ImageIcon editIcon;

	protected ImageIcon newIcon;
	
	protected ImageIcon newBNIcon; 
	
	

	protected ImageIcon informationIcon;

	protected ImageIcon initializeIcon;
	
	protected ImageIcon removeEvidenceIcon;

	protected ImageIcon ellipsisIcon;

	protected ImageIcon decisionNodeIcon;
	
	//by young2
	protected ImageIcon LineCursor;
	
	protected ImageIcon decisionNodeCursor;
	
	protected ImageIcon utilityNodeCursor;
	
	protected ImageIcon residentNodeCursor;
	
	protected ImageIcon ovariableNodeCursor;
	
	protected ImageIcon inputNodeCursor;
	
	protected ImageIcon ellipsisNodeCursor;
		
	protected ImageIcon continueNodeCursor;
	
	protected ImageIcon contextNodeCursor;	

	protected ImageIcon utilityNodeIcon;

	protected ImageIcon selectionIcon;

	protected ImageIcon saveTableIcon;

	protected ImageIcon hierarchyIcon;

	protected ImageIcon gridIcon;

	protected ImageIcon fillIcon;

	protected ImageIcon resetSizeIcon;

	protected ImageIcon openModelIcon;
	
//	protected ImageIcon learningIcon;
	
	
	/* ---------- MEBN Icons -------------- */

	protected ImageIcon contextNodeIcon;

	protected ImageIcon inputNodeIcon;
	
	protected ImageIcon residentNodeIcon;	
	
	protected ImageIcon mfragIcon; 
	
	protected ImageIcon borderResidentNodeIcon; 
	
	protected ImageIcon borderInputNodeIcon; 
	
	protected ImageIcon borderContextNodeIcon; 
	
	protected ImageIcon borderMfragIcon; 
	
	protected ImageIcon boxResidentNodeIcon; 
	
	protected ImageIcon boxInputNodeIcon; 
	
	protected ImageIcon boxContextNodeIcon; 
	
	protected ImageIcon boxMfragIcon; 	
	
	protected ImageIcon eyeIcon; 
	
	protected ImageIcon xIcon; 
	
	protected ImageIcon orangeNodeIcon; 
	
	//by young3
	protected ImageIcon continousNodeIcon; 
	 
	protected ImageIcon greenNodeIcon; 
	
	protected ImageIcon blueNodeIcon; 
	
	protected ImageIcon grayNodeIcon; 
	
	protected ImageIcon yellowNodeIcon; 
	
	protected ImageIcon mTheoryNodeIcon; 
	
	protected ImageIcon setBoxIcon; 
	
	protected ImageIcon functIcon; 
	
	protected ImageIcon stateIcon; 

	protected ImageIcon entityInstanceIcon; 
	
	protected ImageIcon objectEntityIcon; 
	
	protected ImageIcon ovariableNodeIcon; 
	
	protected ImageIcon nodeNodeIcon; 
	
	protected ImageIcon skolenNodeIcon; 
		
	protected ImageIcon emptyNodeIcon; 	
	
	protected ImageIcon argumentsIcon; 	
	
	protected ImageIcon downIcon; 	
	
	protected ImageIcon upIcon; 
	
	protected ImageIcon boxVariablesIcon; 		
	
	protected ImageIcon booleanIcon; 	
	
	protected ImageIcon entityStateIcon; 	
	
	protected ImageIcon booleanStateIcon; 	
	
	protected ImageIcon categoryStateIcon; 	
	
	protected ImageIcon saveFindingsIcon; 	
	
	protected ImageIcon loadFindingsIcon; 	
	
	protected ImageIcon ssbnIcon; 	
	
	//operators

	protected ImageIcon andIcon; 
	
	protected ImageIcon orIcon; 
	
	protected ImageIcon notIcon; 
	
	protected ImageIcon equalIcon; 
	
	protected ImageIcon impliesIcon; 
	
	protected ImageIcon forallIcon; 
	
	protected ImageIcon existsIcon; 
	
	protected ImageIcon iffIcon; 
	
	
	protected ImageIcon editClear; 
	
	protected ImageIcon editUndo; 
	
	protected ImageIcon editDelete; 

	protected ImageIcon editFind;
	
	protected ImageIcon edit; 
	
	protected ImageIcon nodeInstance; 
	
	protected ImageIcon entityInstance; 
	
	protected ImageIcon goNextIcon; 
	
	protected ImageIcon goPreviousIcon; 
	
	protected ImageIcon processStopIcon; 
	
	protected ImageIcon arrowIcon; 
	
	protected ImageIcon triangleIcon; 
	
	protected ImageIcon warningIcon; 
	
	protected ImageIcon deleteClassIcon; 
	
	protected ImageIcon newClassIcon; 

	protected ImageIcon newClassFromFileIcon; 
	
	protected ImageIcon changeNodeTypeIcon; 
	
	protected ImageIcon filterNode;
	
	/** Lazily created by {@link #getTableIcon()}. */
	protected ImageIcon tableIcon;

	private ImageIcon tileHorizontallyIcon;

	private ImageIcon emptyIcon = new ImageIcon(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
	
	
	public static IconController getInstance() {
		if (singleton == null) {
			singleton = new IconController();
		}
		return singleton;
	}

	protected IconController() {
	}
	
	public ImageIcon getEmptyIcon() {
		return emptyIcon;
	}

	/**
	 * Picks the icon a getter hands out: the SVG if it loaded, otherwise the old bitmap,
	 * otherwise the empty icon.
	 * <p>
	 * The toolbar getters return SVG icons since issue #8. {@code FlatSVGIcon} extends
	 * {@link ImageIcon}, so their signatures, and plug-ins compiled against them, are
	 * unchanged. The bitmap fallback keeps a button usable if an SVG is ever missing from
	 * a custom build, instead of showing FlatLaf's red "missing" placeholder.
	 *
	 * @param svg        the SVG icon, or {@code null} if it was not found
	 * @param bitmapPath absolute class-path location of the old bitmap
	 * @return never {@code null}
	 */
	protected ImageIcon svgOrBitmap(ImageIcon svg, String bitmapPath) {
		if (svg != null) {
			return svg;
		}
		java.net.URL url = getClass().getResource(bitmapPath);
		return url == null ? getEmptyIcon() : new ImageIcon(url);
	}
	
	public ImageIcon getTriangleIcon() {
		if (triangleIcon != null) {
			return triangleIcon;
		} else {
			try {
				triangleIcon = new ImageIcon(getClass()
						.getResource("/icons/triangle.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return triangleIcon;
		}
	}
	
	public ImageIcon getWarningIcon() {
		if (warningIcon != null) {
			return warningIcon;
		} else {
			try {
				warningIcon = new ImageIcon(getClass()
						.getResource("/icons/emblem-important.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return warningIcon;
		}
	}
	
	/** The sizes of the brand mark in {@code /icons/brand/unbbayes-<n>.png} (issue #1271). */
	public static final int[] UNBBAYES_ICON_SIZES = { 16, 32, 48, 64, 128, 256, 512, 1024 };

	/**
	 * The UnBBayes brand mark at every size in {@link #UNBBAYES_ICON_SIZES}, smallest first, for
	 * {@link java.awt.Window#setIconImages(java.util.List)}: the window manager picks the size it
	 * needs (16 px in a title bar, 32 to 256 in the Windows taskbar and Alt-Tab, 1024 for the macOS
	 * Dock), so the mark stays sharp instead of being scaled down from one big image (issue #1271).
	 * <p>
	 * The PNGs are rendered from {@code /icons/brand/unbbayes-mark.svg} by
	 * {@code unbbayes.tools.BrandIcons} (test sources). A size missing from the jar is skipped.
	 *
	 * @return the images, possibly empty if none was found
	 */
	public java.util.List<java.awt.Image> getUnBBayesIconImages() {
		java.util.List<java.awt.Image> ret = new java.util.ArrayList<java.awt.Image>();
		for (int size : UNBBAYES_ICON_SIZES) {
			java.net.URL url = getClass().getResource("/icons/brand/unbbayes-" + size + ".png");
			if (url != null) {
				ret.add(new ImageIcon(url).getImage());
			}
		}
		return ret;
	}

	/**
	 * The UnBBayes brand mark, 1024 px ({@code /icons/unbbayes.png}; since issue #1271 the new mark).
	 * For a window icon prefer {@link #getUnBBayesIconImages()}, which has every size.
	 *
	 * @return the icon, or an empty icon if the file is missing
	 */
	public ImageIcon getUnBBayesIcon() {
		if (unbbayesIcon != null) {
			return unbbayesIcon;
		} else {
			try {
				unbbayesIcon = new ImageIcon(getClass()
						.getResource("/icons/unbbayes.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return unbbayesIcon;
		}
	}

	/**
	 * Icon for the light theme. The name dates from the Metal look and feel, which this button used to select.
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/sun.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/metal.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getMetalIcon() {
		if (metalIcon == null) {
			metalIcon = svgOrBitmap(SvgIcons.lucide("sun"), "/icons/metal.gif");
		}
		return metalIcon;
	}

	/**
	 * Icon for the dark theme. The name dates from the Motif look and feel, which this button used to select.
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/moon.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/motif.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getMotifIcon() {
		if (motifIcon == null) {
			motifIcon = svgOrBitmap(SvgIcons.lucide("moon"), "/icons/motif.gif");
		}
		return motifIcon;
	}

	public ImageIcon getWindowsIcon() {
		if (windowsIcon != null) {
			return windowsIcon;
		} else {
			try {
				windowsIcon = new ImageIcon(getClass().getResource(
						"/icons/windows.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return windowsIcon;
		}
	}

	/**
	 * Icon for "cascade windows".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/layers-2.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/cascade.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getCascadeIcon() {
		if (cascadeIcon == null) {
			cascadeIcon = svgOrBitmap(SvgIcons.lucide("layers-2"), "/icons/cascade.gif");
		}
		return cascadeIcon;
	}

	/**
	 * Icon for "tile windows" (stacked one above the other, as MDIDesktopPane.tileFrames does).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/rows-2.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/tile.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getTileIcon() {
		if (tileIcon == null) {
			tileIcon = svgOrBitmap(SvgIcons.lucide("rows-2"), "/icons/tile.gif");
		}
		return tileIcon;
	}
	
	/**
	 * Icon for "tile windows horizontally" (side by side).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/columns-2.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/tileHorizontally.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getTileHorizontallyIcon() {
		if (tileHorizontallyIcon == null) {
			tileHorizontallyIcon = svgOrBitmap(SvgIcons.lucide("columns-2"), "/icons/tileHorizontally.gif");
		}
		return tileHorizontallyIcon;
	}

	/**
	 * Icon for "help".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/circle-question-mark.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/help.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	/**
	 * The UnBBayes Assistant's toolbar icon, a sparkle (issue #711); a text button if SVG
	 * icons are unavailable.
	 */
	public ImageIcon getAssistantIcon() {
		if (assistantIcon == null) {
			assistantIcon = SvgIcons.unbbayes("assistant");
		}
		return assistantIcon;
	}

	private ImageIcon assistantIcon;

	public ImageIcon getHelpIcon() {
		if (helpIcon == null) {
			helpIcon = svgOrBitmap(SvgIcons.lucide("circle-question-mark"), "/icons/help.gif");
		}
		return helpIcon;
	}

	/**
	 * Icon for "global options".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/settings.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/preferences-system.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getGlobalOptionIcon() {
		if (globalOptionIcon == null) {
			globalOptionIcon = svgOrBitmap(SvgIcons.lucide("settings"), "/icons/preferences-system.png");
		}
		return globalOptionIcon;
	}

	public ImageIcon getPrintIcon() {
		if (printIcon != null) {
			return printIcon;
		} else {
			try {
				printIcon = new ImageIcon(getClass()
						.getResource("/icons/document-print.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return printIcon;
		}
	}

	public ImageIcon getVisualizeIcon() {
		if (visualizeIcon != null) {
			return visualizeIcon;
		} else {
			try {
				visualizeIcon = new ImageIcon(getClass().getResource(
						"/icons/visualize.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return visualizeIcon;
		}
	}
	
	/**
	 * Icon for "evaluate the probabilistic network".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/gauge.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/eye.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getEvaluateIcon() {
		if (evaluateIcon == null) {
			evaluateIcon = svgOrBitmap(SvgIcons.lucide("gauge"), "/icons/eye.gif");
		}
		return evaluateIcon;
	}

	/**
	 * Icon for "compile the network".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/bn-compile.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/compile.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getCompileIcon() {
		if (compileIcon == null) {
			compileIcon = svgOrBitmap(SvgIcons.unbbayes("bn-compile"), "/icons/compile.gif");
		}
		return compileIcon;
	}

	/**
	 * Icon for "open" (main toolbar and File menu).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/folder-open.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/document-open.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getOpenIcon() {
		if (openIcon == null) {
			openIcon = svgOrBitmap(SvgIcons.lucide("folder-open"), "/icons/document-open.png");
		}
		return openIcon;
	}

	/**
	 * Icon for "save" (main toolbar and File menu).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/save.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/document-save.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getSaveIcon() {
		if (saveIcon == null) {
			saveIcon = svgOrBitmap(SvgIcons.lucide("save"), "/icons/document-save.png");
		}
		return saveIcon;
	}

	public ImageIcon getReturnIcon() {
		if (returnIcon != null) {
			return returnIcon;
		} else {
			try {
				returnIcon = new ImageIcon(getClass().getResource(
						"/icons/return.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return returnIcon;
		}
	}

	public ImageIcon getDiagnosticMetaphorIcon() {
		if (diagnosticMetaphorIcon != null) {
			return diagnosticMetaphorIcon;
		} else {
			try {
				diagnosticMetaphorIcon = new ImageIcon(getClass().getResource(
						"/icons/diagnostic-metaphor.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return diagnosticMetaphorIcon;
		}
	}

	public ImageIcon getDiagnosticMetaphorRollOverIcon() {
		if (diagnosticMetaphorRollOverIcon != null) {
			return diagnosticMetaphorRollOverIcon;
		} else {
			try {
				diagnosticMetaphorRollOverIcon = new ImageIcon(getClass()
						.getResource("/icons/diagnostics-metaphor.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return diagnosticMetaphorRollOverIcon;
		}
	}

	public ImageIcon getOpenMetaphorIcon() {
		if (openMetaphorIcon != null) {
			return openMetaphorIcon;
		} else {
			try {
				openMetaphorIcon = new ImageIcon(getClass().getResource(
						"/icons/open-metaphor.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return openMetaphorIcon;
		}
	}

	public ImageIcon getOpenMetaphorRollOverIcon() {
		if (openMetaphorRollOverIcon != null) {
			return openMetaphorRollOverIcon;
		} else {
			try {
				openMetaphorRollOverIcon = new ImageIcon(getClass().getResource(
						"/icons/opens-metaphor.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return openMetaphorRollOverIcon;
		}
	}

	public ImageIcon getSaveMetaphorIcon() {
		if (saveMetaphorIcon != null) {
			return saveMetaphorIcon;
		} else {
			try {
				saveMetaphorIcon = new ImageIcon(getClass().getResource(
						"/icons/save-metaphor.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return saveMetaphorIcon;
		}
	}

	public ImageIcon getSaveMetaphorRollOverIcon() {
		if (saveMetaphorRollOverIcon != null) {
			return saveMetaphorRollOverIcon;
		} else {
			try {
				saveMetaphorRollOverIcon = new ImageIcon(getClass().getResource(
						"/icons/saves-metaphor.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return saveMetaphorRollOverIcon;
		}
	}

	public ImageIcon getEmptyStateIcon() {
		if (emptyStateIcon != null) {
			return emptyStateIcon;
		} else {
			try {
				emptyStateIcon = new ImageIcon(getClass().getResource(
						"/icons/empty-state.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return emptyStateIcon;
		}
	}

	/**
	 * Icon of a group of nodes (a folder), e.g. in the hierarchy tree.
	 * <p>
	 * SVG icon (issue #33): {@code icons/svg/lucide/folder.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/folder-small.gif}.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getFolderSmallIcon() {
		if (folderSmallIcon == null) {
			folderSmallIcon = svgOrBitmap(SvgIcons.lucide("folder"), "/icons/folder-small.gif");
		}
		return folderSmallIcon;
	}

	/**
	 * Icon for "add a state" (and other add buttons).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/plus.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/list-add.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getMoreIcon() {
		if (moreIcon == null) {
			moreIcon = svgOrBitmap(SvgIcons.lucide("plus"), "/icons/list-add.png");
		}
		return moreIcon;
	}

	public ImageIcon getNoStateIcon() {
		if (noStateIcon != null) {
			return noStateIcon;
		} else {
			try {
				noStateIcon = new ImageIcon(getClass().getResource(
						"/icons/no-state.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return noStateIcon;
		}
	}

	public ImageIcon getYesStateIcon() {
		if (yesStateIcon != null) {
			return yesStateIcon;
		} else {
			try {
				yesStateIcon = new ImageIcon(getClass().getResource(
						"/icons/yes-state.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return yesStateIcon;
		}
	}

	/**
	 * Icon for "collapse the evidence tree".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/list-chevrons-down-up.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/contract-nodes.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getColapseIcon() {
		if (colapseIcon == null) {
			colapseIcon = svgOrBitmap(SvgIcons.lucide("list-chevrons-down-up"), "/icons/contract-nodes.gif");
		}
		return colapseIcon;
	}
	
	/**
	 * Icon for "match the system theme". The name dates from the home-system look and feel, which this button used to select.
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/monitor.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/home.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getHomeIcon() {
		if (homeIcon == null) {
			homeIcon = svgOrBitmap(SvgIcons.lucide("monitor"), "/icons/home.png");
		}
		return homeIcon;
	}

	/**
	 * Icon for "expand the evidence tree".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/list-chevrons-up-down.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/expand-nodes.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getExpandIcon() {
		if (expandIcon == null) {
			expandIcon = svgOrBitmap(SvgIcons.lucide("list-chevrons-up-down"), "/icons/expand-nodes.gif");
		}
		return expandIcon;
	}

	/**
	 * Icon for "propagate evidence".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/bn-propagate.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/propagate.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getPropagateIcon() {
		if (propagateIcon == null) {
			propagateIcon = svgOrBitmap(SvgIcons.unbbayes("bn-propagate"), "/icons/propagate.gif");
		}
		return propagateIcon;
	}

	/**
	 * Icon for "print preview of the probability table".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/table-preview.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/document-print-preview-table.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getPrintPreviewTableIcon() {
		if (printPreviewTableIcon == null) {
			printPreviewTableIcon = svgOrBitmap(SvgIcons.unbbayes("table-preview"), "/icons/document-print-preview-table.png");
		}
		return printPreviewTableIcon;
	}

	/**
	 * Icon for "print the probability table".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/table-print.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/document-print-table.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getPrintTableIcon() {
		if (printTableIcon == null) {
			printTableIcon = svgOrBitmap(SvgIcons.unbbayes("table-print"), "/icons/document-print-table.png");
		}
		return printTableIcon;
	}

	/**
	 * Icon for "add an arc" between nodes.
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/bn-edge.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/arc.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getEdgeIcon() {
		if (edgeIcon == null) {
			edgeIcon = svgOrBitmap(SvgIcons.unbbayes("bn-edge"), "/icons/arc.gif");
		}
		return edgeIcon;
	}

	/**
	 * Icon for "print the network".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/printer.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/document-print-graph.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getPrintNetIcon() {
		if (printNetIcon == null) {
			printNetIcon = svgOrBitmap(SvgIcons.lucide("printer"), "/icons/document-print-graph.png");
		}
		return printNetIcon;
	}

	/**
	 * Icon for "print preview of the network".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/scan-eye.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/document-print-preview-graph.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getPrintPreviewNetIcon() {
		if (printPreviewNetIcon == null) {
			printPreviewNetIcon = svgOrBitmap(SvgIcons.lucide("scan-eye"), "/icons/document-print-preview-graph.png");
		}
		return printPreviewNetIcon;
	}

	/**
	 * Icon for "save the network as an image".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/image-down.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/document-save-graph.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getSaveNetIcon() {
		if (saveNetIcon == null) {
			saveNetIcon = svgOrBitmap(SvgIcons.lucide("image-down"), "/icons/document-save-graph.png");
		}
		return saveNetIcon;
	}

	/**
	 * Icon of a group of nodes that takes no evidence: the folder of {@link #getFolderSmallIcon()} in the
	 * muted text colour.
	 * <p>
	 * SVG icon (issue #33): {@code icons/svg/lucide/folder.svg} from Lucide, tinted.
	 * Falls back to the old bitmap {@code /icons/folder-small-disabled.gif}.
	 *
	 * @return a 16 px icon whose colour follows the light/dark theme
	 */
	public ImageIcon getFolderSmallDisabledIcon() {
		if (folderSmallDisabledIcon == null) {
			folderSmallDisabledIcon = svgOrBitmap(SvgIcons.tinted(SvgIcons.LUCIDE_DIR + "folder.svg", SvgIcons.TOOLBAR_SIZE,
					() -> CanvasPalette.current().mutedText()), "/icons/folder-small-disabled.gif");
		}
		return folderSmallDisabledIcon;
	}

	/**
	 * Icon of a state of an explanation node, e.g. in the hierarchy tree and the likelihood dialogs:
	 * a small ring in the canvas evidence colour (verde).
	 * <p>
	 * SVG icon (issue #33): {@code icons/svg/unbbayes/bn-state.svg}, tinted.
	 * Falls back to the old bitmap {@code /icons/green-ball.gif}.
	 *
	 * @return a 16 px icon whose colour follows the light/dark theme
	 */
	public ImageIcon getGreenBallIcon() {
		if (greenBallIcon == null) {
			greenBallIcon = svgOrBitmap(SvgIcons.tinted(SvgIcons.UNBBAYES_DIR + "bn-state.svg", SvgIcons.TOOLBAR_SIZE,
					() -> CanvasPalette.current().evidence()), "/icons/green-ball.gif");
		}
		return greenBallIcon;
	}
	

	/**
	 * Icon of a state of a node, e.g. in the hierarchy tree and the likelihood dialogs: a small ring
	 * in the canvas colour of chance nodes (amber, as the old yellow ball).
	 * <p>
	 * SVG icon (issue #33): {@code icons/svg/unbbayes/bn-state.svg}, tinted.
	 * Falls back to the old bitmap {@code /icons/yellow-ball.gif}.
	 *
	 * @return a 16 px icon whose colour follows the light/dark theme
	 */
	public ImageIcon getYellowBallIcon() {
		if (yellowBallIcon == null) {
			yellowBallIcon = svgOrBitmap(SvgIcons.tinted(SvgIcons.UNBBAYES_DIR + "bn-state.svg", SvgIcons.TOOLBAR_SIZE,
					() -> CanvasPalette.current().badge(NodeStyle.Kind.CHANCE)), "/icons/yellow-ball.gif");
		}
		return yellowBallIcon;
	}

	public ImageIcon getNetFileIcon() {
		return netFileIcon;
	}

	public ImageIcon getTxtFileIcon() {
		return txtFileIcon;
	}

	public ImageIcon getArffFileIcon() {
		return arffFileIcon;
	}

	public ImageIcon getAddFolderIcon() {
		if (addFolderIcon != null) {
			return addFolderIcon;
		} else {
			try {
				addFolderIcon = new ImageIcon(getClass().getResource(
						"/icons/add-folder.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return addFolderIcon;
		}
	}

	public ImageIcon getDeleteFolderIcon() {
		if (deleteFolderIcon != null) {
			return deleteFolderIcon;
		} else {
			try {
				deleteFolderIcon = new ImageIcon(getClass().getResource(
						"/icons/delete-folder.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return deleteFolderIcon;
		}
	}

	/**
	 * Icon for "return to edit mode".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/square-pen.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/edit-paste.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getEditIcon() {
		if (editIcon == null) {
			editIcon = svgOrBitmap(SvgIcons.lucide("square-pen"), "/icons/edit-paste.png");
		}
		return editIcon;
	}

	public ImageIcon getRenameFolderIcon() {
		if (renameFolderIcon != null) {
			return renameFolderIcon;
		} else {
			try {
				renameFolderIcon = new ImageIcon(getClass().getResource(
						"/icons/rename-folder.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return renameFolderIcon;
		}
	}

	public ImageIcon getNewIcon() {
		if (newIcon != null) {
			return newIcon;
		} else {
			try {
				newIcon = new ImageIcon(getClass().getResource("/icons/document-new.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return newIcon;
		}
	}
	
	/**
	 * Icon for "new Bayesian network" (main toolbar and File menu).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/file-plus.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/new-bn.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getNewBNIcon() {
		if (newBNIcon == null) {
			newBNIcon = svgOrBitmap(SvgIcons.lucide("file-plus"), "/icons/new-bn.png");
		}
		return newBNIcon;
	}	
	
	
	

	/**
	 * Icon for "remove a state" (and other remove buttons).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/minus.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/list-remove.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getLessIcon() {
		if (lessIcon == null) {
			lessIcon = svgOrBitmap(SvgIcons.lucide("minus"), "/icons/list-remove.png");
		}
		return lessIcon;
	}
	
//	public ImageIcon getUpIcon() {
//		if (upIcon != null) {
//			return upIcon;
//		} else {
//			upIcon = new ImageIcon(getClass().getResource("/icons/up.png"));
//			return upIcon;
//		}
//	}
//	
//	public ImageIcon getDownIcon() {
//		if (downIcon != null) {
//			return downIcon;
//		} else {
//			downIcon = new ImageIcon(getClass().getResource("/icons/down.png"));
//			return downIcon;
//		}
//	}

	/**
	 * Icon for "compilation information (log)".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/info.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/information.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getInformationIcon() {
		if (informationIcon == null) {
			informationIcon = svgOrBitmap(SvgIcons.lucide("info"), "/icons/information.gif");
		}
		return informationIcon;
	}

	/**
	 * Icon for "reset beliefs" (remove all evidence).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/bn-reset-evidence.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/initialize.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getInitializeIcon() {
		if (initializeIcon == null) {
			initializeIcon = svgOrBitmap(SvgIcons.unbbayes("bn-reset-evidence"), "/icons/initialize.gif");
		}
		return initializeIcon;
	}
	
	/**
	 * Icon for "remove the evidence of the selected node".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/bn-remove-evidence.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/removeEvidence.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getRemoveEvidenceIcon() {
		if (removeEvidenceIcon == null) {
			removeEvidenceIcon = svgOrBitmap(SvgIcons.unbbayes("bn-remove-evidence"), "/icons/removeEvidence.gif");
		}
		return removeEvidenceIcon;
	}

	//by young2
	public ImageIcon getLineCursor() {
		if (LineCursor != null) {
			return LineCursor;
		} else {
			try {
				LineCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-line.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return LineCursor;
		}
	}
	
	//by young
	public ImageIcon getContextNodeCursor() {
		if (contextNodeCursor != null) {
			return contextNodeCursor;
		} else {
			try {
				contextNodeCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-context.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return contextNodeCursor;
		}
	}
	
	//by young
	public ImageIcon getContinueNodeCursor() {
		if (continueNodeCursor != null) {
			return continueNodeCursor;
		} else {
			try {
				continueNodeCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-continue.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return continueNodeCursor;
		}
	}
	
	//by young
	public ImageIcon getDecisionNodeCursor() {
		if (decisionNodeCursor != null) {
			return decisionNodeCursor;
		} else {
			try {
				decisionNodeCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-decision.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return decisionNodeCursor;
		}
	}
	
	//by young
	public ImageIcon getEllipsisNodeCursor() {
		if (ellipsisNodeCursor != null) {
			return ellipsisNodeCursor;
		} else {
			try {
				ellipsisNodeCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-ellipsis.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return ellipsisNodeCursor;
		}
	}
	
	//by young
	public ImageIcon getInputNodeCursor() {
		if (inputNodeCursor != null) {
			return inputNodeCursor;
		} else {
			try {
				inputNodeCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-input.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return inputNodeCursor;
		}
	}
	
	//by young
	public ImageIcon getOvariableNodeCursor() {
		if (ovariableNodeCursor != null) {
			return ovariableNodeCursor;
		} else {
			try {
				ovariableNodeCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-ovariable.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return ovariableNodeCursor;
		}
	}
	
	//by young
	public ImageIcon getResidentNodeCursor() {
		if (residentNodeCursor != null) {
			return residentNodeCursor;
		} else {
			try {
				residentNodeCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-resident.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return residentNodeCursor;
		}
	}
	
	//by young
	public ImageIcon getUtilityNodeCursor() {
		if (utilityNodeCursor != null) {
			return utilityNodeCursor;
		} else {
			try {
				utilityNodeCursor = new ImageIcon(getClass().getResource(
						"/icons/cursor-utility.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return utilityNodeCursor;
		}
	}
	
	/**
	 * Icon for "add a decision node" (drawn as a rectangle on the canvas).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/bn-node-decision.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/decision-node.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getDecisionNodeIcon() {
		if (decisionNodeIcon == null) {
			decisionNodeIcon = svgOrBitmap(SvgIcons.unbbayes("bn-node-decision"), "/icons/decision-node.gif");
		}
		return decisionNodeIcon;
	}

	/**
	 * Icon for "add a probabilistic node" (drawn as an ellipse on the canvas).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/bn-node-probabilistic.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/ellipsis.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getEllipsisIcon() {
		if (ellipsisIcon == null) {
			ellipsisIcon = svgOrBitmap(SvgIcons.unbbayes("bn-node-probabilistic"), "/icons/ellipsis.gif");
		}
		return ellipsisIcon;
	}

	/**
	 * Icon for "hierarchy definition".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/list-tree.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/hierarchy.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getHierarchyIcon() {
		if (hierarchyIcon == null) {
			hierarchyIcon = svgOrBitmap(SvgIcons.lucide("list-tree"), "/icons/hierarchy.gif");
		}
		return hierarchyIcon;
	}

	/**
	 * Icon for "save the probability table as an image".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/table-save.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/document-save-table.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getSaveTableIcon() {
		if (saveTableIcon == null) {
			saveTableIcon = svgOrBitmap(SvgIcons.unbbayes("table-save"), "/icons/document-save-table.png");
		}
		return saveTableIcon;
	}

	public ImageIcon getSelectionIcon() {
		if (selectionIcon != null) {
			return selectionIcon;
		} else {
			try {
				selectionIcon = new ImageIcon(getClass().getResource(
						"/icons/selection.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return selectionIcon;
		}
	}

	/**
	 * Icon for "add a utility node" (drawn as a diamond on the canvas).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/unbbayes/bn-node-utility.svg}, drawn for UnBBayes in Lucide's style.
	 * Falls back to the old bitmap {@code /icons/utility-node.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getUtilityNodeIcon() {
		if (utilityNodeIcon == null) {
			utilityNodeIcon = svgOrBitmap(SvgIcons.unbbayes("bn-node-utility"), "/icons/utility-node.gif");
		}
		return utilityNodeIcon;
	}

	/**
	 * Icon for "expand the canvas size".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/expand.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/fill.gif}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getFillIcon() {
		if (fillIcon == null) {
			fillIcon = svgOrBitmap(SvgIcons.lucide("expand"), "/icons/fill.gif");
		}
		return fillIcon;
	}

	public ImageIcon getResetSizeIcon() {
		if (resetSizeIcon != null) {
			return resetSizeIcon;
		} else {
			try {
				resetSizeIcon = new ImageIcon(getClass().getResource(
						"/icons/reset_size.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return resetSizeIcon;
		}
	}

	public ImageIcon getGridIcon() {
		if (gridIcon != null) {
			return gridIcon;
		} else {
			try {
				gridIcon = new ImageIcon(getClass().getResource("/icons/grid.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return gridIcon;
		}
	}

	public ImageIcon getOpenModelIcon() {
		if (openModelIcon != null) {
			return openModelIcon;
		} else {
			try {
				openModelIcon = new ImageIcon(getClass().getResource(
						"/icons/open4.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return openModelIcon;
		}
	}
	
//	public ImageIcon getLearningIcon() {
//		if (learningIcon != null) {
//			return learningIcon;
//		} else {
//			learningIcon = new ImageIcon(getClass().getResource(
//					"/icons/learn.gif"));
//			return learningIcon;
//		}
//	}
	
	public ImageIcon getGrayBorderBoxIcon() {
		if (grayBorderIcon != null) {
			return grayBorderIcon;
		} else {
			try {
				grayBorderIcon = new ImageIcon(getClass().getResource(
						"/icons/gray-border-box.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return grayBorderIcon;
		}
	}
	
	public ImageIcon getGrayBoxBoxIcon() {
		if (grayBoxIcon != null) {
			return grayBoxIcon;
		} else {
			try {
				grayBoxIcon = new ImageIcon(getClass().getResource(
						"/icons/gray-box-box.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return grayBoxIcon;
		}
	}	
	

	public ImageIcon getContextNodeIcon() {
		if (contextNodeIcon != null) {
			return contextNodeIcon;
		} else {
			try {
				contextNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/context-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return contextNodeIcon;
		}
	}
	
	public ImageIcon getInputNodeIcon() {
		if (inputNodeIcon != null) {
			return inputNodeIcon;
		} else {
			try {
				inputNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/input-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return inputNodeIcon;
		}
	}
	
	public ImageIcon getResidentNodeIcon() {
		if (residentNodeIcon != null) {
			return residentNodeIcon;
		} else {
			try {
				residentNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/resident-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return residentNodeIcon;
		}
	}
	
	public ImageIcon getMFragIcon() {
		if (mfragIcon != null) {
			return mfragIcon;
		} else {
			try {
				mfragIcon = new ImageIcon(getClass().getResource(
						"/icons/mfrag.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return mfragIcon;
		}
	}
	
	public ImageIcon getBoxContextIcon() {
		if (boxContextNodeIcon != null) {
			return boxContextNodeIcon;
		} else {
			try {
				boxContextNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/context-box.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return boxContextNodeIcon;
		}
	}
	
	public ImageIcon getBoxInputIcon() {
		if (boxInputNodeIcon != null) {
			return boxInputNodeIcon;
		} else {
			try {
				boxInputNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/input-box.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return boxInputNodeIcon;
		}
	}
	
	public ImageIcon getBoxResidentIcon() {
		if (boxResidentNodeIcon != null) {
			return boxResidentNodeIcon;
		} else {
			try {
				boxResidentNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/resident-box.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return boxResidentNodeIcon;
		}
	}
	
	public ImageIcon getBoxMFragIcon() {
		if (boxMfragIcon != null) {
			return boxMfragIcon;
		} else {
			try {
				boxMfragIcon = new ImageIcon(getClass().getResource(
						"/icons/mfrag-box.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return boxMfragIcon;
		}
	}
	
	public ImageIcon xIcon() {
		if (xIcon != null) {
			return xIcon;
		} else {
			try {
				xIcon = new ImageIcon(getClass().getResource(
						"/icons/x.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return xIcon;
		}
	}	
	
	public ImageIcon getBoxSetIcon() {
		if (setBoxIcon != null) {
			return setBoxIcon;
		} else {
			try {
				setBoxIcon = new ImageIcon(getClass().getResource(
						"/icons/set-box.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return setBoxIcon;
		}
	}	
	
	public ImageIcon getEyeIcon() {
		if (eyeIcon != null) {
			return eyeIcon;
		} else {
			try {
				eyeIcon = new ImageIcon(getClass().getResource(
						"/icons/eye.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return eyeIcon;
		}
	}		
	
	
	public ImageIcon getYellowNodeIcon() {
		if (yellowNodeIcon != null) {
			return yellowNodeIcon;
		} else {
			try {
				yellowNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/yellow-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return yellowNodeIcon;
		}
	}	
	 
	//by young3
	public ImageIcon getContinousNodeIcon() {
		if (continousNodeIcon != null) {
			return continousNodeIcon;
		} else {
			try {
				continousNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/continous-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return continousNodeIcon;
		}
	}	
	
	public ImageIcon getGreenNodeIcon() {
		if (greenNodeIcon != null) {
			return greenNodeIcon;
		} else {
			try {
				greenNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/green-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return greenNodeIcon;
		}
	}	
	
	public ImageIcon getBlueNodeIcon() {
		if (blueNodeIcon != null) {
			return blueNodeIcon;
		} else {
			try {
				blueNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/blue-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return blueNodeIcon;
		}
	}	
	
	public ImageIcon getGrayNodeIcon() {
		if (grayNodeIcon != null) {
			return grayNodeIcon;
		} else {
			try {
				grayNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/gray-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return grayNodeIcon;
		}
	}		
	
	public ImageIcon getOrangeNodeIcon() {
		if (orangeNodeIcon != null) {
			return orangeNodeIcon;
		} else {
			try {
				orangeNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/orange-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return orangeNodeIcon;
		}
	}	
	
	public ImageIcon getMTheoryNodeIcon() {
		if (mTheoryNodeIcon != null) {
			return mTheoryNodeIcon;
		} else {
			try {
				mTheoryNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/mtheory-node.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return mTheoryNodeIcon;
		}
	}	
	
	public ImageIcon getFunctIcon() {
		if (functIcon != null) {
			return functIcon;
		} else {
			try {
				functIcon = new ImageIcon(getClass().getResource(
						"/icons/funct.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return functIcon;
		}
	}	
	
	public ImageIcon getStateIcon() {
		if (stateIcon != null) {
			return stateIcon;
		} else {
			try {
				stateIcon = new ImageIcon(getClass().getResource(
						"/icons/state.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return stateIcon;
		}
	}	
	
	// operators
	
	public ImageIcon getAndIcon() {
		if (andIcon != null) {
			return andIcon;
		} else {
			try {
				andIcon = new ImageIcon(getClass().getResource(
						"/icons/and.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return andIcon;
		}
	}			
		

	public ImageIcon getOrIcon() {
		if (orIcon != null) {
			return orIcon;
		} else {
			try {
				orIcon = new ImageIcon(getClass().getResource(
						"/icons/or.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return orIcon;
		}
	}
	

	public ImageIcon getNotIcon() {
		if (notIcon != null) {
			return notIcon;
		} else {
			try {
				notIcon = new ImageIcon(getClass().getResource(
						"/icons/not.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return notIcon;
		}
	}
	

	public ImageIcon getEqualIcon() {
		if (equalIcon != null) {
			return equalIcon;
		} else {
			try {
				equalIcon = new ImageIcon(getClass().getResource(
						"/icons/equal.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return equalIcon;
		}
	}
	

	public ImageIcon getIffIcon() {
		if (iffIcon != null) {
			return iffIcon;
		} else {
			try {
				iffIcon = new ImageIcon(getClass().getResource(
						"/icons/iff.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return iffIcon;
		}
	}
	

	public ImageIcon getImpliesIcon() {
		if (impliesIcon != null) {
			return impliesIcon;
		} else {
			try {
				impliesIcon = new ImageIcon(getClass().getResource(
						"/icons/implies.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return impliesIcon;
		}
	}
	

	public ImageIcon getForallIcon() {
		if (forallIcon != null) {
			return forallIcon;
		} else {
			try {
				forallIcon = new ImageIcon(getClass().getResource(
						"/icons/forall.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return forallIcon;
		}
	}
	

	public ImageIcon getExistsIcon() {
		if (existsIcon != null) {
			return existsIcon;
		} else {
			try {
				existsIcon = new ImageIcon(getClass().getResource(
						"/icons/exists.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return existsIcon;
		}
	}
	
	
	
	public ImageIcon getEntityInstanceIcon() {
		if (entityInstanceIcon != null) {
			return entityInstanceIcon;
		} else {
			try {
				entityInstanceIcon = new ImageIcon(getClass().getResource(
						"/icons/entityNode.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return entityInstanceIcon;
		}
	}
	
	public ImageIcon getObjectEntityIcon() {
		if (objectEntityIcon != null) {
			return objectEntityIcon;
		} else {
			try {
				objectEntityIcon = new ImageIcon(getClass().getResource(
						"/icons/object-entity.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return objectEntityIcon;
		}
	}
	
	public ImageIcon getOVariableNodeIcon() {
		if (ovariableNodeIcon != null) {
			return ovariableNodeIcon;
		} else {
			try {
				ovariableNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/ovariableNode.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return ovariableNodeIcon;
		}
	}
	
	public ImageIcon getCategoryStateIcon() {
		if (categoryStateIcon != null) {
			return categoryStateIcon;
		} else {
			try {
				categoryStateIcon = new ImageIcon(getClass().getResource(
						"/icons/category-state.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return categoryStateIcon;
		}
	}
	
	public ImageIcon getEntityStateIcon() {
		if (entityStateIcon != null) {
			return entityStateIcon;
		} else {
			try {
				entityStateIcon = new ImageIcon(getClass().getResource(
						"/icons/entity-state.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return entityStateIcon;
		}
	}
	
	public ImageIcon getBooleanStateIcon() {
		if (booleanStateIcon != null) {
			return booleanStateIcon;
		} else {
			try {
				booleanStateIcon = new ImageIcon(getClass().getResource(
						"/icons/boolean-state.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return booleanStateIcon;
		}
	}
	
	public ImageIcon getNodeNodeIcon() {
		if (nodeNodeIcon != null) {
			return nodeNodeIcon;
		} else {
			try {
				nodeNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/nodeNode.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return nodeNodeIcon;
		}
	}
	
	public ImageIcon getEmptyNodeIcon() {
		if (emptyNodeIcon != null) {
			return emptyNodeIcon;
		} else {
			try {
				emptyNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/emptyNode.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return emptyNodeIcon;
		}
	}	
	
	public ImageIcon getArgumentsIcon() {
		if (argumentsIcon != null) {
			return argumentsIcon;
		} else {
			try {
				argumentsIcon = new ImageIcon(getClass().getResource(
						"/icons/arguments.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return argumentsIcon;
		}
	}
	
	public ImageIcon getSkolenNodeIcon() {
		if (skolenNodeIcon != null) {
			return skolenNodeIcon;
		} else {
			try {
				skolenNodeIcon = new ImageIcon(getClass().getResource(
						"/icons/skolenNode.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return skolenNodeIcon;
		}
	}	
	
	public ImageIcon getDownIcon() {
		if (downIcon != null) {
			return downIcon;
		} else {
			try {
				downIcon = new ImageIcon(getClass().getResource(
						"/icons/down.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return downIcon;
		}
	}	
	
	public ImageIcon getUpIcon() {
		if (upIcon != null) {
			return upIcon;
		} else {
			try {
				upIcon = new ImageIcon(getClass().getResource(
						"/icons/up.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return upIcon;
		}
	}

	public ImageIcon getBoxVariablesIcon() {
		if (boxVariablesIcon != null) {
			return boxVariablesIcon;
		} else {
			try {
				boxVariablesIcon = new ImageIcon(getClass().getResource(
						"/icons/boxVariables.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return boxVariablesIcon;
		}
	}	
	
	public ImageIcon getBooleanIcon() {
		if (booleanIcon != null) {
			return booleanIcon;
		} else {
			try {
				booleanIcon = new ImageIcon(getClass().getResource(
						"/icons/boolean.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return booleanIcon;
		}
	}

	public ImageIcon getEdit() {
		if (edit != null) {
			return edit;
		} else {
			try {
				edit = new ImageIcon(getClass().getResource(
						"/icons/edit.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return edit;
		}
	}

	public ImageIcon getEditClear() {
		if (editClear != null) {
			return editClear;
		} else {
			try {
				editClear = new ImageIcon(getClass().getResource(
						"/icons/edit-clear.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return editClear;
		}
	}

	public ImageIcon getEditUndo() {
		if (editUndo != null) {
			return editUndo;
		} else {
			try {
				editUndo = new ImageIcon(getClass().getResource(
						"/icons/edit-undo.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return editUndo;
		}
	}
	
	/**
	 * Icon for "delete the selected items".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/trash-2.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/edit-delete.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getEditDelete() {
		if (editDelete == null) {
			editDelete = svgOrBitmap(SvgIcons.lucide("trash-2"), "/icons/edit-delete.png");
		}
		return editDelete;
	}
	
	/**
	 * Icon for "search for a node".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/search.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/edit-find.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getEditFind() {
		if (editFind == null) {
			editFind = svgOrBitmap(SvgIcons.lucide("search"), "/icons/edit-find.png");
		}
		return editFind;
	}
	
	/**
	 * Icon for "filter nodes".
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/funnel.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/filter-node.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getFiterNodeIcon() {
		if (filterNode == null) {
			filterNode = svgOrBitmap(SvgIcons.lucide("funnel"), "/icons/filter-node.png");
		}
		return filterNode;
	}
	
	public ImageIcon getEntityInstance() {
		if (entityInstance != null) {
			return entityInstance;
		} else {
			try {
				entityInstance = new ImageIcon(getClass().getResource(
						"/icons/entity-intance.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return entityInstance;
		}
	}

	public ImageIcon getNodeInstance() {
		if (nodeInstance != null) {
			return nodeInstance;
		} else {
			try {
				nodeInstance = new ImageIcon(getClass().getResource(
						"/icons/node-instance.gif"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return nodeInstance;
		}
	}	
	
	public ImageIcon getGoNextInstance() {
		if (goNextIcon != null) {
			return goNextIcon;
		} else {
			try {
				goNextIcon = new ImageIcon(getClass().getResource(
						"/icons/go-next.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return goNextIcon;
		}
	}	
	
	public ImageIcon getGoPreviousInstance() {
		if (goPreviousIcon != null) {
			return goPreviousIcon;
		} else {
			try {
				goPreviousIcon = new ImageIcon(getClass().getResource(
						"/icons/go-previous.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return goPreviousIcon;
		}
	}	
	
	public ImageIcon getProcessStopInstance() {
		if (processStopIcon != null) {
			return processStopIcon;
		} else {
			try {
				processStopIcon = new ImageIcon(getClass().getResource(
						"/icons/process-stop.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return processStopIcon;
		}
	}	
	
	public ImageIcon getSaveFindingsInstance() {
		if (saveFindingsIcon != null) {
			return saveFindingsIcon;
		} else {
			try {
				saveFindingsIcon = new ImageIcon(getClass().getResource(
						"/icons/save-findings.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return saveFindingsIcon;
		}
	}	
	
	public ImageIcon getLoadFindingsInstance() {
		if (loadFindingsIcon != null) {
			return loadFindingsIcon;
		} else {
			try {
				loadFindingsIcon = new ImageIcon(getClass().getResource(
						"/icons/load-findings.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return loadFindingsIcon;
		}
	}	
	
	public ImageIcon getSsbnIcon() {
		if (ssbnIcon != null) {
			return ssbnIcon;
		} else {
			try {
				ssbnIcon = new ImageIcon(getClass().getResource(
						"/icons/ssbn.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return ssbnIcon;
		}
	}	
	
	/**
	 * Icon for the selection tool (reset the cursor).
	 * <p>
	 * SVG icon (issue #8): {@code icons/svg/lucide/mouse-pointer-2.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/arrow.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getArrowIcon() {
		if (arrowIcon == null) {
			arrowIcon = svgOrBitmap(SvgIcons.lucide("mouse-pointer-2"), "/icons/arrow.png");
		}
		return arrowIcon;
	}	
	
	public ImageIcon getDeleteClassIcon() {
		if (deleteClassIcon != null) {
			return deleteClassIcon;
		} else {
			deleteClassIcon = this.getEditDelete();
			return deleteClassIcon;
		}
	}	
	
	public ImageIcon getNewClassFromFileIcon() {
		if (newClassFromFileIcon != null) {
			return newClassFromFileIcon;
		} else {
			newClassFromFileIcon = this.getOpenIcon();
			return newClassFromFileIcon;
		}
	}
	
	public ImageIcon getNewClassIcon() {
		if (newClassIcon != null) {
			return newClassIcon;
		} else {
			try {
				newClassIcon = new ImageIcon(getClass().getResource("/icons/class-new.png"));
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return newClassIcon;
		}
	}
	
	public ImageIcon getChangeNodeTypeIcon() {
		if (changeNodeTypeIcon != null) {
			return changeNodeTypeIcon;
		} else {
			try {
				// a plug-in node type without its own icon (issue #50)
				changeNodeTypeIcon = svgOrBitmap(SvgIcons.lucide("puzzle"), "/icons/change-node-type.gif");
			} catch (NullPointerException e) {
				return getEmptyIcon();
			}
			return changeNodeTypeIcon;
		}
	}

	/**
	 * @return the tableIcon
	 */
	/**
	 * Icon of the "Table" tab of the node editor.
	 * <p>
	 * SVG icon (issue #33): {@code icons/svg/lucide/table.svg} from Lucide.
	 * Falls back to the old bitmap {@code /icons/tableIcon.png}, which stays in the jar for plug-ins.
	 *
	 * @return a 16 px icon that follows the light/dark theme
	 */
	public ImageIcon getTableIcon() {
		if (tableIcon == null) {
			tableIcon = svgOrBitmap(SvgIcons.lucide("table"), "/icons/tableIcon.png");
		}
		return tableIcon;
	}

	/**
	 * @param tileHorizontallyIcon the tileHorizontallyIcon to set
	 */
	protected void setTileHorizontallyIcon(ImageIcon tileHorizontallyIcon) {
		this.tileHorizontallyIcon = tileHorizontallyIcon;
	}
	
	
}