package com.tacztycoon.economy;

/** Business licenses (bought at the Shopkeeper, used once): permanent perks stored on the player's account. */
public final class Licenses {
    /** +5% on every sale per level (Bronze, Silver, Gold). */
    public static final String SALES = "sales";
    public static final double SALES_BONUS = 0.05D;
    /** Bounties for the armed undead x1.5. */
    public static final String BOUNTY = "bounty";
    /** Shipping Crates pay 10 points more of the price. */
    public static final String LOGISTICS = "logistics";
    /** Two more delivery orders at a time. */
    public static final String CONTRACTOR = "contractor";
    /** Your Sentry Turrets earn the full bounty instead of half. */
    public static final String DEFENCE = "defence";

    private Licenses() {
    }

    public static int maxLevel(String perk) {
        return SALES.equals(perk) ? 3 : 1;
    }
}
