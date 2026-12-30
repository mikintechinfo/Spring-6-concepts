/*
Freeware License, some rights reserved

Copyright (c) 2023 Iuliana Cosmina

Permission is hereby granted, free of charge, to anyone obtaining a copy 
of this software and associated documentation files (the "Software"), 
to work with the Software within the limits of freeware distribution and fair use. 
This includes the rights to use, copy, and modify the Software for personal use. 
Users are also allowed and encouraged to submit corrections and modifications 
to the Software for the benefit of other users.

It is not allowed to reuse,  modify, or redistribute the Software for 
commercial use in any way, or for a user's educational materials such as books 
or blog articles without prior permission from the copyright holder. 

The above copyright notice and this permission notice need to be included 
in all copies or substantial portions of the software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS OR APRESS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
package com.spring6.beaninjection.chapter2.methodinject;

import com.spring6.beaninjection.chapter2.methodinject.component.LockOpener;
import com.spring6.beaninjection.chapter2.methodinject.config.LookupConfig;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.util.StopWatch;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;

import static java.lang.System.out;

/**
 * Created by mpatel
 */
public class MethodInjectionDemo {
    public static void main(String... args) {
        var ctx = new AnnotationConfigApplicationContext(LookupConfig.class);

        var abstractLockOpener = ctx.getBean("abstractLockOpener", LockOpener.class);
        var standardLockOpener = ctx.getBean("standardLockOpener", LockOpener.class);
        var objectProviderLockOpener = ctx.getBean("objectProviderLockOpener", LockOpener.class);

        out.println("-------------------------abstractLockOpener--------------------------------------");
        displayInfo("abstractLockOpener", abstractLockOpener);
        out.println("-------------------------standardLockOpener--------------------------------------");
        displayInfo("standardLockOpener", standardLockOpener);
        out.println("-------------------------objectProviderLockOpener--------------------------------------");
        displayInfo("objectProviderLockOpener", objectProviderLockOpener);
        out.println("---------------------------------------------------------------------------------");
    }

    public static void displayInfo(String beanName, LockOpener lockOpener) {
        var keyHelperOne = lockOpener.getMyKeyOpener();
        var keyHelperTwo = lockOpener.getMyKeyOpener();

        out.println("[" + beanName + "]: KeyHelper Instances the Same?  " + (keyHelperOne == keyHelperTwo));

        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        System.gc();
        MemoryUsage heapBefore = memoryMXBean.getHeapMemoryUsage();

        long peakMem = 0;
        var stopWatch = new StopWatch();
        stopWatch.start("lookupDemo");

        for (var x = 0; x < 10; x++) {
            var keyHelper = lockOpener.getMyKeyOpener();
            keyHelper.open();
            long current = memoryMXBean.getHeapMemoryUsage().getUsed();
            if (current > peakMem) {
                peakMem = current;
            }
        }
        stopWatch.stop();
        out.println("10000 gets took " + stopWatch.getTotalTimeMillis() + " ms");

        System.gc();
        MemoryUsage heapAfter = memoryMXBean.getHeapMemoryUsage();

        long baseMem = heapBefore.getUsed();
        long extraAllocated = peakMem - baseMem;
        out.println("[" + beanName + "]: Heap before loop: " + String.format("%.2f", baseMem / 1024.0 / 1024.0) + " MB");
        out.println("[" + beanName + "]: Heap peak (max during loop): " + String.format("%.2f", peakMem / 1024.0 / 1024.0) + " MB");
        out.println("[" + beanName + "]: Extra memory allocated: " + String.format("%.2f", extraAllocated / 1024.0 / 1024.0) + " MB");
        out.println("[" + beanName + "]: Heap after GC: " + String.format("%.2f", heapAfter.getUsed() / 1024.0 / 1024.0) + " MB");
    }
    // from logs we can see creating new prototype object taking less time. but might be consuming memory.
}



