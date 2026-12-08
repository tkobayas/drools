/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.drools.ruleunits.impl;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.Set;

import org.drools.ruleunits.api.RuleUnit;
import org.drools.ruleunits.api.RuleUnitData;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RuleUnitProviderImplClassLoaderTest {

    @Test
    void getRuleUnit_returnsCachedInstanceForSameClassLoader() {
        RuleUnitProviderImpl provider = new RuleUnitProviderImpl();

        HelloWorldUnit unit1 = new HelloWorldUnit();
        RuleUnit<HelloWorldUnit> ruleUnit1 = provider.getRuleUnit(unit1);
        assertThat(ruleUnit1).isNotNull();

        HelloWorldUnit unit2 = new HelloWorldUnit();
        RuleUnit<HelloWorldUnit> ruleUnit2 = provider.getRuleUnit(unit2);
        assertThat(ruleUnit2).isSameAs(ruleUnit1);
    }

    @Test
    void getRuleUnit_regeneratesWhenClassLoaderChanges() throws Exception {
        RuleUnitProviderImpl provider = new RuleUnitProviderImpl();

        HelloWorldUnit unit1 = new HelloWorldUnit();
        RuleUnit<HelloWorldUnit> ruleUnit1 = provider.getRuleUnit(unit1);
        assertThat(ruleUnit1).isNotNull();

        URL classesUrl = HelloWorldUnit.class.getProtectionDomain().getCodeSource().getLocation();
        ClassLoader originalCL = HelloWorldUnit.class.getClassLoader();

        try (ChildFirstClassLoader childCL = new ChildFirstClassLoader(
                new URL[]{classesUrl}, originalCL, HelloWorldUnit.class.getName())) {

            Class<?> reloadedClass = childCL.loadClass(HelloWorldUnit.class.getName());
            assertThat(reloadedClass.getClassLoader()).isNotSameAs(originalCL);
            assertThat(reloadedClass).isNotSameAs(HelloWorldUnit.class);

            RuleUnitData reloadedUnit = (RuleUnitData) reloadedClass.getDeclaredConstructor().newInstance();
            RuleUnit<?> ruleUnit2 = provider.getRuleUnit(reloadedUnit);

            assertThat(ruleUnit2).isNotNull();
            assertThat(ruleUnit2).isNotSameAs(ruleUnit1);
        }
    }

    @Test
    void invalidateRuleUnits_worksAcrossClassLoaders() throws Exception {
        RuleUnitProviderImpl provider = new RuleUnitProviderImpl();

        HelloWorldUnit unit1 = new HelloWorldUnit();
        RuleUnit<HelloWorldUnit> ruleUnit1 = provider.getRuleUnit(unit1);
        assertThat(ruleUnit1).isNotNull();

        URL classesUrl = HelloWorldUnit.class.getProtectionDomain().getCodeSource().getLocation();
        ClassLoader originalCL = HelloWorldUnit.class.getClassLoader();

        try (ChildFirstClassLoader childCL = new ChildFirstClassLoader(
                new URL[]{classesUrl}, originalCL, HelloWorldUnit.class.getName())) {

            @SuppressWarnings("unchecked")
            Class<? extends RuleUnitData> reloadedClass =
                    (Class<? extends RuleUnitData>) childCL.loadClass(HelloWorldUnit.class.getName());

            int invalidated = provider.invalidateRuleUnits(reloadedClass);
            assertThat(invalidated).isEqualTo(1);
        }
    }

    private static class ChildFirstClassLoader extends URLClassLoader {
        private final Set<String> childFirstClasses;

        ChildFirstClassLoader(URL[] urls, ClassLoader parent, String... childFirstClasses) {
            super(urls, parent);
            this.childFirstClasses = Set.of(childFirstClasses);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                if (childFirstClasses.contains(name)) {
                    Class<?> c = findLoadedClass(name);
                    if (c == null) {
                        c = findClass(name);
                    }
                    if (resolve) {
                        resolveClass(c);
                    }
                    return c;
                }
                return super.loadClass(name, resolve);
            }
        }
    }
}
