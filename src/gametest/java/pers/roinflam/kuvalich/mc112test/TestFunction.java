package pers.roinflam.kuvalich.mc112test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** 一条登记好的用例，字段对应 1.20.1 的 {@code TestFunction} */
public final class TestFunction {
    private final String batchName;
    private final String testName;
    private final String structureName;
    private final int maxTicks;
    private final long setupTicks;
    private final boolean required;
    private final Method method;

    TestFunction(String batchName, String testName, String structureName, int maxTicks, long setupTicks,
                 boolean required, Method method) {
        this.batchName = batchName;
        this.testName = testName;
        this.structureName = structureName;
        this.maxTicks = maxTicks;
        this.setupTicks = setupTicks;
        this.required = required;
        this.method = method;
    }

    void run(GameTestHelper helper) {
        try {
            Object owner = Modifier.isStatic(method.getModifiers()) ? null : method.getDeclaringClass().newInstance();
            method.invoke(owner, helper);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException) {
                throw (RuntimeException) e.getCause();
            }
            throw new RuntimeException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    public String getBatchName() {
        return batchName;
    }

    public String getTestName() {
        return testName;
    }

    public String getStructureName() {
        return structureName;
    }

    public int getMaxTicks() {
        return maxTicks;
    }

    public long getSetupTicks() {
        return setupTicks;
    }

    public boolean isRequired() {
        return required;
    }

    public Method getMethod() {
        return method;
    }

    @Override
    public String toString() {
        return testName;
    }
}
