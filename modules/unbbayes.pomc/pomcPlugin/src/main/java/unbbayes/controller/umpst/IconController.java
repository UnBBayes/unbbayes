package unbbayes.controller.umpst;

import javax.swing.ImageIcon;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import unbbayes.gui.SvgIcons;

/**
 * Created this UMPST specific icon controller in order to allow the addition 
 * of new icons without having to change UnBBayes core.
 * <p>
 * Every icon is an SVG that follows the light and dark themes (#1809): generic actions
 * (add, edit, delete, search, save, undo) use the core's Lucide icons, and the UMP-ST icons
 * are drawn in this plug-in under {@code /icons/svg/}. Each keeps the size of the bitmap it
 * replaces, and falls back to that bitmap if the SVG can't be loaded. The core calls used
 * here ({@link SvgIcons#fromUrl}, {@link SvgIcons#lucide} and {@code svgOrBitmap}) are in
 * core 4.38.64 and later, which plugin.xml requires.
 * 
 * @author Laecio Santos (laecio@gmail.com)
 *
 */
public class IconController extends unbbayes.controller.IconController {
	
	private static final long serialVersionUID = -8636074503907649076L;

	private static IconController singleton;

	protected ImageIcon umpstIcon;
	protected ImageIcon implementingIcon;
	protected ImageIcon requirementsIcon;
	protected ImageIcon analysisIcon;
	protected ImageIcon addIcon;
	protected ImageIcon addIconP;
	protected ImageIcon deleteIcon;
	protected ImageIcon editIcon;
	protected ImageIcon listAdd;
	protected ImageIcon reuseAttribute;
	protected ImageIcon searchIcon;
	protected ImageIcon cancelSearchIcon;
	protected ImageIcon saveObjectIcon;
	protected ImageIcon returnWithoutSaveIcon;
	protected ImageIcon leftDoubleArrowIcon;
	protected ImageIcon rigthDoubleArrowIcon;
	protected ImageIcon relationshipIcon;
	protected ImageIcon returnIcon;
	protected ImageIcon cicleGoalIcon;
	protected ImageIcon cicleGoalPIcon;
	protected ImageIcon cicleHypothesisIcon;
	protected ImageIcon cicleEntityIcon;
	protected ImageIcon cicleAttributeIcon;
	protected ImageIcon cicleRelationshipIcon;
	protected ImageIcon cicleRuleIcon;
	protected ImageIcon cicleGroupIcon;

	public static IconController getInstance() {
		if (singleton == null) {
			singleton = new IconController();
		}
		return singleton;
	}

	/**
	 * Loads one of this plug-in's SVGs, falling back to its old bitmap.
	 *
	 * @param name   file name under {@code /icons/svg/}, without {@code .svg}
	 * @param size   width and height in pixels: the size of the old bitmap
	 * @param bitmap class-path location of the old bitmap
	 * @return the SVG, or the bitmap if the SVG is missing
	 */
	protected ImageIcon ownSvg(String name, int size, String bitmap) {
		return svgOrBitmap(resize(SvgIcons.fromUrl(getClass().getResource("/icons/svg/" + name + ".svg")), size), bitmap);
	}

	/**
	 * Loads one of the core's Lucide icons, falling back to this plug-in's old bitmap.
	 *
	 * @param name   Lucide icon name, such as {@code "plus"}
	 * @param size   width and height in pixels: the size of the old bitmap
	 * @param bitmap class-path location of the old bitmap
	 * @return the SVG, or the bitmap if the core has no such icon
	 */
	protected ImageIcon lucideSvg(String name, int size, String bitmap) {
		return svgOrBitmap(resize(SvgIcons.lucide(name), size), bitmap);
	}

	/**
	 * Redraws an SVG icon at another size; other icons (and null) are returned unchanged.
	 *
	 * @param icon an icon from {@link SvgIcons}, or null
	 * @param size width and height in pixels
	 * @return the icon at that size
	 */
	static ImageIcon resize(ImageIcon icon, int size) {
		if (icon instanceof FlatSVGIcon && icon.getIconWidth() != size) {
			return ((FlatSVGIcon) icon).derive(size, size);
		}
		return icon;
	}

	/**
	 * @return the icon for the UMP-ST module: a clipboard with a checklist (16 px)
	 */
	public ImageIcon getUmpstIcon() {
		if (umpstIcon == null) {
			umpstIcon = ownSvg("umpst", 16, "/icons/ump.png");
		}
		return umpstIcon;
	}

	/**
	 * @return the icon for the Implementation phase: a red square (10 px)
	 */
	public ImageIcon getImplementingIcon() {
		if (implementingIcon == null) {
			implementingIcon = ownSvg("phase-implementation", 10, "/icons/implementing.png");
		}
		return implementingIcon;
	}

	/**
	 * @return the icon for the Requirements phase: a blue square (10 px)
	 */
	public ImageIcon getRequirementsIcon() {
		if (requirementsIcon == null) {
			requirementsIcon = ownSvg("phase-requirements", 10, "/icons/requirements.png");
		}
		return requirementsIcon;
	}

	/**
	 * @return the icon for the Analysis and Design phase: a green square (10 px)
	 */
	public ImageIcon getAnalysisDesignIcon() {
		if (analysisIcon == null) {
			analysisIcon = ownSvg("phase-analysis", 10, "/icons/analysis.png");
		}
		return analysisIcon;
	}

	/**
	 * @return the icon for add (22 px)
	 */
	public ImageIcon getAddIcon() {
		if (addIcon == null) {
			addIcon = lucideSvg("plus", 22, "/icons/add.gif");
		}
		return addIcon;
	}

	/**
	 * @return the icon for add, small (16 px)
	 */
	public ImageIcon getAddIconP() {
		if (addIconP == null) {
			addIconP = lucideSvg("plus", 16, "/icons/add_p.png");
		}
		return addIconP;
	}

	/**
	 * @return the icon for delete (22 px)
	 */
	public ImageIcon getDeleteIcon() {
		if (deleteIcon == null) {
			deleteIcon = lucideSvg("trash-2", 22, "/icons/del.gif");
		}
		return deleteIcon;
	}

	/**
	 * @return the icon for edit (22 px)
	 */
	public ImageIcon getEditUMPIcon() {
		if (editIcon == null) {
			editIcon = lucideSvg("square-pen", 22, "/icons/edit.gif");
		}
		return editIcon;
	}

	/**
	 * @return the icon for add to the list (16 px)
	 */
	public ImageIcon getListAddIcon() {
		if (listAdd == null) {
			listAdd = lucideSvg("plus", 16, "/icons/list-add-5.png");
		}
		return listAdd;
	}

	/**
	 * @return the icon for reuse an attribute: two arrows in a circle (16 px)
	 */
	public ImageIcon getReuseAttributeIcon() {
		if (reuseAttribute == null) {
			reuseAttribute = ownSvg("reuse", 16, "/icons/arrow-refresh.png");
		}
		return reuseAttribute;
	}

	/**
	 * @return the icon for search (16 px)
	 */
	public ImageIcon getSearchIcon() {
		if (searchIcon == null) {
			searchIcon = lucideSvg("search", 16, "/icons/search_p.png");
		}
		return searchIcon;
	}

	/**
	 * @return the icon for cancel the search: a magnifier with a cross (16 px)
	 */
	public ImageIcon getCancelSearchIcon() {
		if (cancelSearchIcon == null) {
			cancelSearchIcon = ownSvg("search-cancel", 16, "/icons/cancelsearch_p.png");
		}
		return cancelSearchIcon;
	}

	/**
	 * @return the icon for save (22 px)
	 */
	public ImageIcon getSaveObjectIcon() {
		if (saveObjectIcon == null) {
			saveObjectIcon = lucideSvg("save", 22, "/icons/document-save-2.png");
		}
		return saveObjectIcon;
	}

	/**
	 * @return the icon for return without saving: a page and an arrow back (22 px)
	 */
	public ImageIcon getReturnWithoutSaveIcon() {
		if (returnWithoutSaveIcon == null) {
			returnWithoutSaveIcon = ownSvg("revert", 22, "/icons/document-revert-3.png");
		}
		return returnWithoutSaveIcon;
	}

	/**
	 * @return the icon for move all to the left list (22 px)
	 */
	public ImageIcon getLeftDoubleArrowIcon() {
		if (leftDoubleArrowIcon == null) {
			leftDoubleArrowIcon = ownSvg("chevrons-left", 22, "/icons/arrow-left-double-3.png");
		}
		return leftDoubleArrowIcon;
	}

	/**
	 * @return the icon for move all to the right list (22 px)
	 */
	public ImageIcon getRigthDoubleArrowIcon() {
		if (rigthDoubleArrowIcon == null) {
			rigthDoubleArrowIcon = ownSvg("chevrons-right", 22, "/icons/arrow-right-double-3.png");
		}
		return rigthDoubleArrowIcon;
	}

	/**
	 * @return the icon for relationships: two linked boxes (20 px)
	 */
	public ImageIcon getRelationshipIcon() {
		if (relationshipIcon == null) {
			relationshipIcon = ownSvg("relationship", 20, "/icons/layer-lower.png");
		}
		return relationshipIcon;
	}

	/**
	 * @return the icon for return (undo) (22 px)
	 */
	public ImageIcon getReturnIcon() {
		if (returnIcon == null) {
			returnIcon = lucideSvg("undo-2", 22, "/icons/edit-undo-3.png");
		}
		return returnIcon;
	}

	/**
	 * @return the icon for goals: a blue circle with G (32 px)
	 */
	public ImageIcon getCicleGoalIcon() {
		if (cicleGoalIcon == null) {
			cicleGoalIcon = ownSvg("cycle-goal", 32, "/icons/circle_blue_goal.png");
		}
		return cicleGoalIcon;
	}

	/**
	 * @return the icon for goals, small (its old bitmap, circle_blue_goal-P.png, was never in the plug-in) (16 px)
	 */
	public ImageIcon getCicleGoalPIcon() {
		if (cicleGoalPIcon == null) {
			cicleGoalPIcon = ownSvg("cycle-goal", 16, "/icons/circle_blue_goal.png");
		}
		return cicleGoalPIcon;
	}

	/**
	 * @return the icon for hypotheses: a grey circle with H (32 px)
	 */
	public ImageIcon getCicleHypothesisIcon() {
		if (cicleHypothesisIcon == null) {
			cicleHypothesisIcon = ownSvg("cycle-hypothesis", 32, "/icons/circle_grey_hypothesis.png");
		}
		return cicleHypothesisIcon;
	}

	/**
	 * @return the icon for entities: a green circle with E (32 px)
	 */
	public ImageIcon getCicleEntityIcon() {
		if (cicleEntityIcon == null) {
			cicleEntityIcon = ownSvg("cycle-entity", 32, "/icons/circle_green_entity.png");
		}
		return cicleEntityIcon;
	}

	/**
	 * @return the icon for attributes: a yellow circle with A (32 px)
	 */
	public ImageIcon getCicleAttributeIcon() {
		if (cicleAttributeIcon == null) {
			cicleAttributeIcon = ownSvg("cycle-attribute", 32, "/icons/circle_yellow_attribute.png");
		}
		return cicleAttributeIcon;
	}

	/**
	 * @return the icon for relationships: an orange circle with R (32 px)
	 */
	public ImageIcon getCicleRelationshipIcon() {
		if (cicleRelationshipIcon == null) {
			cicleRelationshipIcon = ownSvg("cycle-relationship-circle", 32, "/icons/circle_orange_relationship.png");
		}
		return cicleRelationshipIcon;
	}

	/**
	 * @return the icon for rules: a red circle with RL (32 px)
	 */
	public ImageIcon getCicleRuleIcon() {
		if (cicleRuleIcon == null) {
			cicleRuleIcon = ownSvg("cycle-rule", 32, "/icons/button_red_rules.png");
		}
		return cicleRuleIcon;
	}

	/**
	 * @return the icon for groups: a teal circle with G (32 px)
	 */
	public ImageIcon getCicleGroupIcon() {
		if (cicleGroupIcon == null) {
			cicleGroupIcon = ownSvg("cycle-group", 32, "/icons/circle_green_group.png");
		}
		return cicleGroupIcon;
	}

}
