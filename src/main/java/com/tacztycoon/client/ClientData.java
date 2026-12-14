package com.tacztycoon.client;

import com.tacztycoon.economy.PriceTable;

/**
 * Client-side copy of the player's account and the price table.
 * Deliberately has no client-only imports so packets can reference it safely on any side.
 */
public final class ClientData {
    private static volatile PriceTable prices = PriceTable.EMPTY;
    private static long balance;
    private static long lifetime;
    private static int rank;
    private static long nextThreshold = -1L;
    private static double saleMultiplier = 1.0D;
    private static boolean hasAccount;
    private static int prestige;
    private static String company = "";
    private static long companyBalance;
    private static int finalePhase;
    private static net.minecraft.core.BlockPos finaleLz;
    private static boolean evacuated;

    public static void setFinale(int phase, net.minecraft.core.BlockPos lz, boolean evac) {
        finalePhase = phase;
        finaleLz = lz;
        evacuated = evac;
    }

    /** 0 none, 1 the final siege, 2 the helicopter is coming or waiting. */
    public static int finalePhase() {
        return finalePhase;
    }

    public static net.minecraft.core.BlockPos finaleLz() {
        return finaleLz;
    }

    public static boolean evacuated() {
        return evacuated;
    }

    private static long nextHordeDay = -1L;
    private static int hordeNumber;
    private static int hordeWaves;

    public static void setHorde(long day, int number, int waves) {
        nextHordeDay = day;
        hordeNumber = number;
        hordeWaves = waves;
    }

    /** The day whose night is the next horde night, or -1. */
    public static long nextHordeDay() {
        return nextHordeDay;
    }

    public static int hordeNumber() {
        return hordeNumber;
    }

    public static int hordeWaves() {
        return hordeWaves;
    }

    private ClientData() {
    }

    public static void setAccount(long balance, long lifetime, int rank, long nextThreshold, double saleMultiplier) {
        ClientData.balance = balance;
        ClientData.lifetime = lifetime;
        ClientData.rank = rank;
        ClientData.nextThreshold = nextThreshold;
        ClientData.saleMultiplier = saleMultiplier;
        ClientData.hasAccount = true;
    }

    public static void setExtras(int prestige, String company, long companyBalance) {
        ClientData.prestige = prestige;
        ClientData.company = company == null ? "" : company;
        ClientData.companyBalance = companyBalance;
    }

    public static int prestige() {
        return prestige;
    }

    public static String company() {
        return company;
    }

    public static long companyBalance() {
        return companyBalance;
    }

    public static void setPrices(PriceTable table) {
        prices = table;
    }

    public static void reset() {
        prices = PriceTable.EMPTY;
        balance = 0L;
        lifetime = 0L;
        rank = 0;
        nextThreshold = -1L;
        saleMultiplier = 1.0D;
        hasAccount = false;
        prestige = 0;
        company = "";
        companyBalance = 0L;
    }

    public static PriceTable prices() {
        return prices;
    }

    public static long balance() {
        return balance;
    }

    public static long lifetime() {
        return lifetime;
    }

    public static int rank() {
        return rank;
    }

    public static long nextThreshold() {
        return nextThreshold;
    }

    public static double saleMultiplier() {
        return saleMultiplier;
    }

    public static boolean hasAccount() {
        return hasAccount;
    }
}
