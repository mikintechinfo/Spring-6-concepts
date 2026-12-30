package com.spring6.beaninjection.chapter2.methodinject.component;

import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

@Component("keyHelper")
@Scope("prototype")
public class KeyHelper {
    public void open(){
    }
}