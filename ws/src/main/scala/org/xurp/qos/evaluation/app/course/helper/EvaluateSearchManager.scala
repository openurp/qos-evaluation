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

package org.xurp.qos.evaluation.app.course.helper

import org.openurp.base.model.Department
import org.openurp.base.model.Semester
import scala.compiletime.uninitialized

class EvaluateSearchManager {

  var  semester:Semester = uninitialized

  var  department:Department = uninitialized
  /*
   * 院系总评人次
   */
  var  countAll:Long = uninitialized
//  总评人数
  var  stdAll:Long = uninitialized
  /*
   * 院系实评人次
   */
  var  haveFinish:Long = uninitialized
//  实评人数
  var stdFinish:Long = uninitialized
  /*
   * 完成率
   */
  var  finishRate:String = uninitialized
  var  stdRate:String = uninitialized
}
