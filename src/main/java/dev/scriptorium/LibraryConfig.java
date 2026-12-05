package dev.scriptorium;
import net.neoforged.neoforge.common.ModConfigSpec;

final class LibraryConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    static final ModConfigSpec.IntValue STACKS = number("baseVolumeStacks", 8, 1, 2048, "Normal item stacks in a base Storage Volume. Existing items stay stored if reduced.");
    static final ModConfigSpec.IntValue RANGE = number("bookmarkRange", 32, 1, 256, "Maximum distance in blocks for a new Bookmark link.");
    static final ModConfigSpec.IntValue GNOSIS = number("gnosisLevels", 1, 1, 100, "Experience levels per sheet of Gnosis, in addition to a gold ingot.");
    static final ModConfigSpec.IntValue FLUID=number("baseFluidMb",8000,1000,1000000,"Fluid capacity per base volume in mB.");
    static final ModConfigSpec.IntValue ENERGY=number("baseEnergyFe",32000,1,10000000,"FE capacity per base electric volume.");
    static final ModConfigSpec.IntValue XP=number("baseExperiencePoints",256,1,1000000,"XP points per base experience volume.");
    static final ModConfigSpec.BooleanValue UNENDING=B.comment("Permit crafting and output of Unending Volumes.").define("enableUnendingVolumes",true);
    static final ModConfigSpec.IntValue CREATURE_RATE=number("creatureAtlasInterval",12000,20,12000000,"Loaded ticks per generated creature drop.");
    static final ModConfigSpec.IntValue SEED_RATE=number("seedAtlasInterval",12000,20,12000000,"Loaded ticks per generated crop or tree item.");
    static final ModConfigSpec.DoubleValue WIRE_COST=B.defineInRange("wirelessXpPerItem",0.02,0.0,1000.0);
    static final ModConfigSpec.BooleanValue SPELLS=B.define("enableSpellVolumes",true), CHEM=B.define("enableChemicalVolumes",true), SOURCE=B.define("enableSourceVolumes",true);
    static final java.util.Map<String,ModConfigSpec.BooleanValue> SCHOOL_SWITCHES=schoolSwitches();
    private static java.util.Map<String,ModConfigSpec.BooleanValue> schoolSwitches(){
        var m=new java.util.LinkedHashMap<String,ModConfigSpec.BooleanValue>();for(String id:java.util.List.of("fire","ice","lightning","holy","ender","blood","evocation","nature","eldritch","other"))m.put("school_"+id,B.define("enableSpellSchool_"+id,true));return m;
    }
    static boolean on(ModConfigSpec.BooleanValue v){return !SPEC.isLoaded()||v.get();}
    static final ModConfigSpec.DoubleValue WORM_SIZE=B.comment("Bookworm body scale relative to the vanilla silverfish model.").defineInRange("minimumBookwormScale",1.25,0.5,3.0);
    static final ModConfigSpec.IntValue LARGE_PERIOD=number("largeArmillaryTicksPerLevel",12000,1,12000000,"Ticks per free experience level for the attuned online player.");
    static final ModConfigSpec.IntValue SMALL_PERIOD=number("rudimentaryArmillaryTicksPerLevel",24000,1,12000000,"Fuelled ticks per level for a rudimentary sphere.");
    static final ModConfigSpec.IntValue SHELVES_PER_LEVEL=number("archiveShelvesPerExtraLevel",15,1,512,"Fully occupied six-bay shelves per level beyond the enchantment's native maximum.");
    static final ModConfigSpec.IntValue ENCHANT_CAP=number("archiveMaximumLevel",10,1,10,"Highest level the archive can write.");
    static final ModConfigSpec.BooleanValue ALLOW_CONFLICTS=B.define("archiveAllowIncompatibleEnchantments",false);
    static final ModConfigSpec.IntValue HAPPY_TICKS=number("familiarHappinessTicks",12000,20,2400000,"Ticks a serving at a Familiar's Font keeps a familiar Happy.");
    static final ModConfigSpec.IntValue HAPPY_BONUS=number("familiarHappySpeedPercent",25,0,100,"Percent increase in Happy travel and library work rate.");
    static final ModConfigSpec.IntValue GIFT_COOLDOWN=number("keeperGiftCooldownTicks",24000,20,2400000,"Minimum ticks between generated gifts. A random interval of up to half this value is added.");
    static final ModConfigSpec.BooleanValue BRANCH_LOADING=B.comment("Allow opted-in Lodestones of Remembrance to keep library chunks ticking.").define("enableRemembranceLoading",true);
    static final ModConfigSpec.IntValue STONE_RADIUS=number("maximumRemembranceRadius",1,0,2,"Largest selectable chunk radius around one lodestone.");
    static final ModConfigSpec.IntValue STONE_LIMIT=number("remembranceLimitPerPlayer",4,0,64,"Active lodestones per owner across all dimensions.");
    static final ModConfigSpec.DoubleValue ARMILLARY_BASE=B.defineInRange("siderealBaseXpPerSecond",1.0,0.0,1024.0);
    static final ModConfigSpec.DoubleValue ARMILLARY_NETHER=B.defineInRange("siderealNetherMultiplier",0.5,0.0,32.0), ARMILLARY_END=B.defineInRange("siderealEndMultiplier",2.0,0.0,32.0);
    static final ModConfigSpec.DoubleValue ARMILLARY_SKY=B.defineInRange("siderealSkyExponent",1.5,0.0,16.0), ARMILLARY_NIGHT=B.defineInRange("siderealNightExponent",3.0,0.0,16.0), ARMILLARY_DEEP=B.defineInRange("siderealDeepDarkExponent",10.0,0.0,16.0);
    static final ModConfigSpec.DoubleValue ARMILLARY_HIGHLANDS=B.defineInRange("siderealEndHighlandsExponent",3.0,0.0,16.0), ARMILLARY_VOID=B.defineInRange("siderealEndVoidExponent",10.0,0.0,16.0);
    static final ModConfigSpec.BooleanValue ARMILLARY_LOAD=B.define("allowSiderealChunkLoading",true);
    static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> SPELL_CAPS=B.defineListAllowEmpty("archiveIndividualCaps",java.util.List.<String>of(),()->"minecraft:sharpness=10",v->v instanceof String s&&s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+=(10|[1-9])"));
    static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> SPELL_EXCLUSIONS=B.defineListAllowEmpty("archiveCompatibilityExclusions",java.util.List.<String>of(),()->"minecraft:mending",v->v instanceof String s&&net.minecraft.resources.ResourceLocation.tryParse(s)!=null);
    static final ModConfigSpec SPEC = B.build();
    private static ModConfigSpec.IntValue number(String key,int initial,int min,int max,String help) {
        return B.comment(help).defineInRange(key, initial, min, max);
    }
    static int value(ModConfigSpec.IntValue option) { return SPEC.isLoaded() ? option.get() : option.getDefault(); }
}
