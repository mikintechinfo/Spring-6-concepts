package com.spring6.beancreation.chapter1.decoupled.impl;

import com.spring6.beancreation.chapter1.decoupled.MessageProvider;

// @Bean please note like stereotype annotations @componenet, @controller we can not define any class Beean
// we can just declare bean where we need to load
public class HelloWorldMessageProvider implements MessageProvider {

    public HelloWorldMessageProvider(){
        System.out.println(" --> HelloWorldMessageProvider: constructor called");
    }

    @Override
    public String getMessage() {
        return "Hello World! from HelloWorldMessageProvider  getMessage()";
    }
}
