package com.haunc0716.fithire.service;

public interface TextToSpeechService {

    byte[] generateSpeech(
            String text,
            String voice
    );
}
