package com.preventdefencexp;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class PreventDefenceXPPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(PreventDefenceXPPlugin.class);
		RuneLite.main(args);
	}
}