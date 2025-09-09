package com.preventdefencexp;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import javax.inject.Inject;

import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@Slf4j
@PluginDescriptor(
		name = "Prevent Defence XP",
		description = "Removes attack options when using Defence XP gaining styles (Defence XP risk)"
)
public class PreventDefenceXPPlugin extends Plugin
{
	private int equippedWeaponTypeVarbit = -1;
	private AttackStyle attackStyle;
	private final EnumSet<Skill> warnedSkills = EnumSet.noneOf(Skill.class);
	private boolean warnedSkillSelected;
	private boolean overlayAdded;
	private static final String ATTACK = "Attack";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private PreventDefenceXPOverlay overlay;

	@Override
	protected void startUp() throws Exception
	{
		// By default, the only skill that needs to be checked is defence.
		warnedSkills.add(Skill.DEFENCE);
		overlayAdded = false;
		clientThread.invoke(() ->
		{
			// Check the equipped weapon upon login to get the starting attack style based on the current Varbit
			// then it will update the warnedSkillSelected based on if it's defence or not. This will determine
			// the onMenuEntryAdded and onMenuOpened events - if the attack option should be removed or not
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				int attackStyleVarbit = client.getVarpValue(VarPlayerID.COM_MODE);
				equippedWeaponTypeVarbit = client.getVarbitValue(VarbitID.COMBAT_WEAPON_CATEGORY);
				int castingModeVarbit = client.getVarbitValue(VarbitID.AUTOCAST_DEFMODE);
				updateAttackStyle(
						equippedWeaponTypeVarbit,
						attackStyleVarbit,
						castingModeVarbit);
				updateWarning();

				// Check on login whether the overlay should be shown or not
				if (isWarnedSkillSelected() && client.getVarpValue(172) == 0 && !overlayAdded) {
					overlayManager.add(overlay);
					overlayAdded = true;
				} else if (!isWarnedSkillSelected() || client.getVarpValue(172) == 1) {
					overlayManager.remove(overlay);
					overlayAdded = false;
				}
			}
		});
	}

	@Override
	protected void shutDown()
	{
		warnedSkills.clear();
		overlayManager.remove(overlay);
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		// Whenever the Varbit changes, recheck the attack style of the weapon and update the warning accordingly
		if (event.getVarpId() == VarPlayerID.COM_MODE
				|| event.getVarbitId() == VarbitID.COMBAT_WEAPON_CATEGORY
				|| event.getVarbitId() == VarbitID.AUTOCAST_DEFMODE)
		{
			final int currentAttackStyleVarbit = client.getVarpValue(VarPlayerID.COM_MODE);
			final int currentEquippedWeaponTypeVarbit = client.getVarbitValue(VarbitID.COMBAT_WEAPON_CATEGORY);
			final int currentCastingModeVarbit = client.getVarbitValue(VarbitID.AUTOCAST_DEFMODE);

			equippedWeaponTypeVarbit = currentEquippedWeaponTypeVarbit;

			updateAttackStyle(equippedWeaponTypeVarbit, currentAttackStyleVarbit,
					currentCastingModeVarbit);
			updateWarning();
		}

		// Every varbit change, we will also check if the warned skill is selected and if auto-retaliate is turned on.
		// If it is, then we will add the overlay to tell the user to turn off auto retaliate. Otherwise, we will just
		// remove the overlay.
		if (isWarnedSkillSelected() && client.getVarpValue(172) == 0 && !overlayAdded) {
			overlayManager.add(overlay);
			overlayAdded = true;
		} else if (!isWarnedSkillSelected() || client.getVarpValue(172) == 1) {
			overlayManager.remove(overlay);
			overlayAdded = false;
		}
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		// This prevents it from being the left-click default. It will check to see if the event's option is Attack and
		// if the current attack style will give Defence XP. If it does, then it will de-prioritize the Attack on the
		// left click. This, in tandem with the onMenuOpened removing the attack option, will effectively make it
		// impossible for a user to attack anything except for auto-retaliate

		if (event.getOption().equalsIgnoreCase(ATTACK) && isWarnedSkillSelected())
		{
			MenuEntry[] menuEntries = client.getMenu().getMenuEntries();
			MenuEntry last = menuEntries[menuEntries.length - 1];

			if (last.getOption().equals(event.getOption()) && last.getTarget().equals(event.getTarget()))
			{
				last.setDeprioritized(true);
				client.getMenu().setMenuEntries(menuEntries);
			}
		}
	}

	@Subscribe(
			priority = -1
	)
	public void onMenuOpened(MenuOpened event)
	{
		// This event will remove the attack option from the menu on a right click if the warned skill (Defence) is
		// currently selected
		if (isWarnedSkillSelected()) {
			MenuEntry[] menuEntries = client.getMenu().getMenuEntries();
			List<MenuEntry> alteredMenuEntries = new ArrayList<>();

			for (MenuEntry menuEntry : menuEntries)
			{
				if (!ATTACK.equals(menuEntry.getOption()))
				{
					alteredMenuEntries.add(menuEntry);
				}
			}

			client.getMenu().setMenuEntries(alteredMenuEntries.toArray(new MenuEntry[0]));
		}
	}

	private void updateAttackStyle(int equippedWeaponType, int attackStyleIndex, int castingMode)
	{
		AttackStyle[] attackStyles = getWeaponTypeStyles(equippedWeaponType);
		if (attackStyleIndex < attackStyles.length)
		{
			// from script4525
			// Even though the client has 5 attack styles for Staffs, only attack styles 0-4 are used, with an additional
			// casting mode set for defensive casting
			if (attackStyleIndex == 4)
			{
				attackStyleIndex += castingMode;
			}

			attackStyle = attackStyles[attackStyleIndex];
			if (attackStyle == null)
			{
				attackStyle = AttackStyle.OTHER;
			}
		}
	}

	private AttackStyle[] getWeaponTypeStyles(int weaponType)
	{
		// from script4525
		int weaponStyleEnum = client.getEnum(EnumID.WEAPON_STYLES).getIntValue(weaponType);
		if (weaponStyleEnum == -1)
		{
			// Blue moon spear
			if (weaponType == 22)
			{
				return new AttackStyle[]{
						AttackStyle.ACCURATE, AttackStyle.AGGRESSIVE, null, AttackStyle.DEFENSIVE, AttackStyle.CASTING, AttackStyle.DEFENSIVE_CASTING
				};
			}

			if (weaponType == 30)
			{
				// Partisan
				return new AttackStyle[]{
						AttackStyle.ACCURATE, AttackStyle.AGGRESSIVE, AttackStyle.AGGRESSIVE, AttackStyle.DEFENSIVE
				};
			}
			return new AttackStyle[0];
		}
		int[] weaponStyleStructs = client.getEnum(weaponStyleEnum).getIntVals();

		AttackStyle[] styles = new AttackStyle[weaponStyleStructs.length];
		int i = 0;
		for (int style : weaponStyleStructs)
		{
			StructComposition attackStyleStruct = client.getStructComposition(style);
			String attackStyleName = attackStyleStruct.getStringValue(ParamID.ATTACK_STYLE_NAME);

			AttackStyle attackStyle = AttackStyle.valueOf(attackStyleName.toUpperCase());
			if (attackStyle == AttackStyle.OTHER)
			{
				// "Other" is used for no style
				++i;
				continue;
			}

			// "Defensive" is used for Defensive and also Defensive casting
			if (i == 5 && attackStyle == AttackStyle.DEFENSIVE)
			{
				attackStyle = AttackStyle.DEFENSIVE_CASTING;
			}

			styles[i++] = attackStyle;
		}
		return styles;
	}

	boolean isWarnedSkillSelected()
	{
		return warnedSkillSelected;
	}

	// update the 'warned skill selected' flag and also rebuild the hide widgets table
	private void updateWarning()
	{
		warnedSkillSelected = false;
		if (attackStyle != null)
		{
			for (Skill skill : attackStyle.getSkills())
			{
				if (warnedSkills.contains(skill))
				{
					warnedSkillSelected = true;
					break;
				}
			}
		}
	}


}

@Getter
enum AttackStyle
{
	ACCURATE("Accurate", Skill.ATTACK),
	AGGRESSIVE("Aggressive", Skill.STRENGTH),
	DEFENSIVE("Defensive", Skill.DEFENCE),
	CONTROLLED("Controlled", Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE),
	RANGING("Ranging", Skill.RANGED),
	LONGRANGE("Longrange", Skill.RANGED, Skill.DEFENCE),
	CASTING("Casting", Skill.MAGIC),
	DEFENSIVE_CASTING("Defensive Casting", Skill.MAGIC, Skill.DEFENCE),
	OTHER("Other");

	private final String name;
	private final Skill[] skills;

	AttackStyle(String name, Skill... skills)
	{
		this.name = name;
		this.skills = skills;
	}
}