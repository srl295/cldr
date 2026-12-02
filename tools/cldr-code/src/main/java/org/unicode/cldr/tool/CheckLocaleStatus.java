package org.unicode.cldr.tool;

import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.unicode.cldr.draft.XLikelySubtags;
import org.unicode.cldr.test.SubmissionLocales;
import org.unicode.cldr.util.*;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.ibm.icu.util.ULocale;


@CLDRTool(alias="check-locale-status", description="check the status of one or more locale codes")
public class CheckLocaleStatus {
    private static Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    enum Mode { tsv, json };
    static Mode mode = Mode.tsv;

    private final static class LocaleInfo {
        // original name
        final String original;
        LocaleInfo(String s) {
            this.original = s;
        }
        String cldrLocale;
        String maximalLocale;
        String localeNote;
        String haveData;
        String bcp47;
        String englishName;
        String autonym;
        String coverage;
        String purview;
    }

    static void usage(){
       throw new RuntimeException("Usage: " + CheckLocaleStatus.class.getSimpleName() + " [ --json ] locale code...");
    }

    public static void main(String args[]) {
        final Set<String> locs = new TreeSet<>();
        for(final String a : args) {
            if (a.equals("--json")) {
                mode = Mode.json;
            } else {
                locs.add(a);
            }
        }
        if(locs.isEmpty()) {
            usage();
        }
        
        write(analyze(locs));
    }

    private static void write(Map<String,LocaleInfo> analyze) {
        if(mode == Mode.json) {
            System.out.println(gson.toJson(analyze.values().toArray()));
        } else {
            writeHeader();
            analyze.entrySet().forEach(e -> writeEntry(e));
            writeFooter();
        }
    }

    private static void writeFooter() {
        switch(mode) {
            case tsv:
                break;
            default: throw new IllegalArgumentException(mode.name());
        }
    }

    private static void writeEntry(Entry<String,LocaleInfo> e) {
        final LocaleInfo info = e.getValue();
        switch(mode) {
            case tsv:
                    System.out.println(
                        notNullStr(info.original    )+"\t"+
                        notNullStr(info.cldrLocale    )+"\t"+
                        notNullStr(info.bcp47       )+"\t"+
                        notNullStr(info.englishName )+"\t"+
                        notNullStr(info.autonym     )+"\t"+
                        notNullStr(info.haveData    )+"\t"+
                        notNullStr(info.coverage    )+"\t"+
                        notNullStr(info.purview     )+"\t"+
                        notNullStr(info.localeNote)
                    );
                    break;
            default: throw new IllegalArgumentException(mode.name());
        }
    }

    private static String notNullStr(String s) {
        if(s == null || s.isBlank()) return "-";
        return s;
    }

    private static void writeHeader() {
        switch(mode) {
            case tsv:
                System.out.println("ORIGINAL\t"+
                    "CLDR\t"+
                    "BCP47\t"+
                    "English\t"+
                    "Autonym\t"+
                    "CLDRData\t"+
                    "CLDRCoverage\t"+
                    "CLDRPurview\t"+
                    "LocaleNote");
                break;
            default: throw new IllegalArgumentException(mode.name());
        }
    }

    private static Map<String,LocaleInfo> analyze(Set<String> locs) {
        Map<String, LocaleInfo> out = new TreeMap<>();
        for(final String l : locs) {
            out.put(l, analyze(l));
        }
        return out;
    }

    final static CLDRConfig config = CLDRConfig.getInstance();
    final static SupplementalDataInfo sdi = config.getSupplementalDataInfo();
    final static NameGetter nameGetter = new NameGetter(config.getEnglish());
    final static CalculatedCoverageLevels ccl = CalculatedCoverageLevels.getInstance();
    private static LocaleInfo analyze(String l) {
        LocaleInfo info = new LocaleInfo(l);

        analyzeCldrLocale(info);
        analyzeDataLocation(info);


        return info;
    }

    private static void analyzeCldrLocale(LocaleInfo info) {
        if(config.getCommonSeedExemplarsFactory().getAvailable().contains(info.original)) {
            // short cut: original locale id works
            info.cldrLocale = info.original;
        } else {
            final String fromLsr = XLikelySubtags.LSR.from(ULocale.forLanguageTag(info.original)).toString();
            if(!fromLsr.equals(info.original)) {
                        info.localeNote = "aliased";

                        info.cldrLocale = fromLsr;
            } else {
                info.localeNote = "not found";
            }
        }
    }

    private static void analyzeDataLocation(LocaleInfo info) {
        if (info.cldrLocale != null) {
            if(config.getCldrFactory().getAvailable().contains(info.cldrLocale)) {
                info.haveData = "common";
            } else if(config.getCommonSeedExemplarsFactory()
                .getAvailable().contains(info.cldrLocale)) {
                // double check
                info.haveData = "exemplars";
            }
            if (info.haveData != null) {
                try {
                    CLDRFile f = config.getCommonSeedExemplarsFactory().make(info.cldrLocale, true, false);
                    NameGetter autoGetter = new NameGetter(f);
                    info.autonym = autoGetter.getNameFromIdentifier(info.cldrLocale);
                } catch(Throwable t) {
                    // TODO: getter doesn't seem to have errors, but returns the code. suboptimal.
                    info.autonym = "ERROR: " + t.getMessage();
                }
                if (info.autonym != null && info.autonym.equals(info.cldrLocale)) {
                    info.autonym = null; 
                }
                info.coverage = ccl.getEffectiveCoverageLevel(info.cldrLocale).name().toLowerCase();
                if(info.coverage != null && info.coverage.equals("undetermined")) {
                    // not a helpful item
                    info.coverage = null;
                }
            }
            info.bcp47 = CLDRLocale.getInstance(info.cldrLocale).toLanguageTag();
            if (SubmissionLocales.isTcLocale(CLDRLocale.getInstance(info.cldrLocale))) {
                info.purview = "TC";
            }
        } else {
            info.englishName = nameGetter.getNameFromIdentifier(info.original);
        }
    }
}