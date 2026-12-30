package com.spring6.beaninjection.chapter2.methodinject.component;

import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import static java.lang.System.out;

@Component("keyHelper")
@Scope("prototype")
public class KeyHelper {

    public void open() {
        out.println("KeyHelper open called throught class "+this.getClass().getSimpleName() + "@" + Integer.toHexString(System.identityHashCode(this)));
    }
}