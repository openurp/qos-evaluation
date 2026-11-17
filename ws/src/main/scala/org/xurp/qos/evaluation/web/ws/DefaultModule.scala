/*
 * Copyright (C) 2014, The OpenURP Software.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.xurp.qos.evaluation.web.ws

import org.beangle.commons.cdi.BindModule

/** WS 根模块：域模块见 `web.ws.{admin,student,teacher,department,questionnaire,publik}.DefaultModule`。 */
class DefaultModule extends BindModule {
  override protected def binding(): Unit = {
    // 各域 WS 由对应域的 DefaultModule 绑定；此模块保留为 web.ws 组合入口。
  }
}
