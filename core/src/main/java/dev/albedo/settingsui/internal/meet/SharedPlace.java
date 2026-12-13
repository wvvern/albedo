// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.meet;

import java.lang.management.ManagementFactory;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.management.Attribute;
import javax.management.AttributeList;
import javax.management.DynamicMBean;
import javax.management.InstanceAlreadyExistsException;
import javax.management.JMException;
import javax.management.MBeanInfo;
import javax.management.MBeanServer;
import javax.management.ObjectName;

/**
 * The one object that all copies of this library in a game share, whatever their class loaders are. Only this class names javax.management, so
 * that a Java without it fails here, where Meeting catches it.
 */
final class SharedPlace implements DynamicMBean {
    private static final String ATTRIBUTE = "mods";
    private final Map<Object, Object> mods = new ConcurrentHashMap<>();

    private SharedPlace() {}

    @SuppressWarnings("unchecked")
    static Map<Object, Object> mods() throws JMException {
        MBeanServer server = ManagementFactory.getPlatformMBeanServer();
        ObjectName name = new ObjectName("settingsui:type=mods,family=" + Family.NAME);
        try {
            if (!server.isRegistered(name)) server.registerMBean(new SharedPlace(), name);
        } catch (InstanceAlreadyExistsException anotherModWasFaster) {
            // Its map is the one to use.
        }
        return (Map<Object, Object>) server.getAttribute(name, ATTRIBUTE);
    }

    @Override public Object getAttribute(String name) { return mods; }

    @Override public void setAttribute(Attribute attribute) {}

    @Override public AttributeList getAttributes(String[] names) { return new AttributeList(); }

    @Override public AttributeList setAttributes(AttributeList attributes) { return new AttributeList(); }

    @Override public Object invoke(String name, Object[] arguments, String[] types) { return null; }

    @Override
    public MBeanInfo getMBeanInfo() {
        return new MBeanInfo(Object.class.getName(), "Installed mods with this settings menu", null, null, null, null);
    }
}
