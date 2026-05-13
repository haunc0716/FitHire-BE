package com.haunc0716.fithire.util;

public class JsonCleanerUtil {

    public static String clean(
            String raw
    ) {

        return raw
                .replace("```json", "")
                .replace("```", "")
                .trim();
    }
}