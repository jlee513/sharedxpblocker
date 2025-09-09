package com.preventdefencexp;

import net.runelite.api.Client;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.ComponentOrientation;
import net.runelite.client.ui.overlay.components.LineComponent;

import javax.inject.Inject;
import java.awt.*;


public class PreventDefenceXPOverlay extends OverlayPanel
{
    private final Client client;


    @Inject
    private PreventDefenceXPOverlay(Client client)
    {
        this.client = client;

        panelComponent.setWrap(true);
        panelComponent.setOrientation(ComponentOrientation.VERTICAL);

        setPosition(OverlayPosition.TOP_LEFT);
        setPriority(OverlayPriority.HIGH);
        setResizable(true);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        String message = "Auto Retaliate is turned on and your attack options will give Defence XP. Turn OFF Auto Retaliate!";
        panelComponent.getChildren().clear();

        panelComponent.getChildren().add(LineComponent.builder()
                .left(message)
                .build());

        if (client.getGameCycle() % 40 >= 20)
        {
            panelComponent.setBackgroundColor(new Color(255, 0, 0, 150));
        } else
        {
            panelComponent.setBackgroundColor(new Color(70, 61, 50, 150));
        }
        return super.render(graphics);
    }
}
