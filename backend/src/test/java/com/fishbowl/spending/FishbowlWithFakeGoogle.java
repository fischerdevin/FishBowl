package com.fishbowl.spending;

import org.springframework.boot.SpringApplication;

/** Runs the API with a stand-in for Google, to try Google sign-in without credentials. See the README. */
class FishbowlWithFakeGoogle {

    public static void main(String[] args) {
        SpringApplication.from(FishbowlSpendingApplication::main).with(FakeGoogle.Config.class).run(args);
    }
}
